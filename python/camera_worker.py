"""One worker thread per camera implementing the paper's pipeline:

  frame -> Haar face detection -> recognise (authorised / unknown)
        -> unknown person? -> LRCN behaviour analysis on a 20-frame window
        -> suspicious AND unauthorised (confirmed N times) -> screenshot + alert to backend

The backend then sends the SMS (Twilio) and e-mail (SMTP) with the screenshot.
"""
import logging
import re
import threading
import time
from collections import deque
from datetime import datetime

import cv2
import numpy as np

import backend_client
import config
from behavior import get_predictor, preprocess_frame
from face_manager import FaceDetector
from mask_detector import MaskDetector
from audio_detector import get_sound_monitor

log = logging.getLogger("worker")
MAX_WIDTH = 640
VOTE_NEEDED, VOTE_WINDOW = 3, 5   # unknown must appear in 3 of the last 5 detection cycles
GREEN, RED, ORANGE, WHITE = (80, 200, 80), (60, 60, 230), (0, 165, 255), (255, 255, 255)


def parse_source(raw):
    """Validate the stream string. Returns (value_for_opencv, is_file)."""
    raw = (raw or "").strip()
    if re.fullmatch(r"\d{1,2}", raw):                       # local webcam index, e.g. "0"
        return int(raw), False
    if raw.lower().startswith("sample:"):                   # demo video inside python/samples/
        name = re.sub(r"[^A-Za-z0-9._-]", "", raw[7:])
        path = config.SAMPLES_DIR / name
        if not name or not path.is_file():
            raise ValueError(f"Sample video '{name}' not found in python/samples/")
        return str(path), True
    if re.match(r"^(https?|rtsp)://", raw, re.IGNORECASE):
        return raw, False
    raise ValueError("Stream must be http(s)://, rtsp://, a webcam index like 0, or sample:file.mp4")


class CameraWorker(threading.Thread):
    def __init__(self, camera_id, name, source, owner_id, face_store):
        super().__init__(daemon=True, name=f"camera-{camera_id}")
        self.camera_id = int(camera_id)
        self.camera_name = name
        self.owner_id = int(owner_id)
        self.source, self.is_file = parse_source(source)
        self.face_store = face_store
        self._stop_evt = threading.Event()
        self._cond = threading.Condition()
        self._jpeg = None
        self.status = "CONNECTING"
        self.last_behavior = None

    # ------------------------------------------------------------------ control
    def stop(self):
        self._stop_evt.set()
        with self._cond:
            self._cond.notify_all()

    def mjpeg(self):
        """Generator used by the /stream route."""
        last = None
        while not self._stop_evt.is_set():
            with self._cond:
                self._cond.wait(timeout=5)
                jpeg = self._jpeg
            if jpeg is None or jpeg is last:
                continue
            last = jpeg
            yield b"--frame\r\nContent-Type: image/jpeg\r\n\r\n" + jpeg + b"\r\n"

    # ------------------------------------------------------------------ helpers
    def _heartbeat(self, status):
        self.status = status
        threading.Thread(target=backend_client.send_heartbeat, args=(self.camera_id, status),
                         daemon=True).start()

    def _open(self):
        cap = cv2.VideoCapture(self.source)
        try:
            cap.set(cv2.CAP_PROP_BUFFERSIZE, 1)
        except Exception:  # noqa: BLE001
            pass
        return cap if cap.isOpened() else None

    def _send_alert(self, alert_type, severity, message, confidence, frame):
        ok, buf = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, 85])
        jpeg = buf.tobytes() if ok else None
        threading.Thread(target=backend_client.send_alert,
                         args=(self.camera_id, alert_type, severity, message, confidence, jpeg),
                         daemon=True).start()
        log.info("[cam %s] ALERT %s/%s (%.2f)", self.camera_id, severity, alert_type, confidence)

    # ------------------------------------------------------------------ main loop
    def run(self):
        detector = FaceDetector()
        mask_detector = MaskDetector()
        sound_monitor = get_sound_monitor(self.camera_id, self.camera_name)
        predictor = get_predictor()
        hog = None
        if config.USE_PERSON_DETECTOR:
            hog = cv2.HOGDescriptor()
            hog.setSVMDetector(cv2.HOGDescriptor_getDefaultPeopleDetector())

        buffer = deque(maxlen=config.SEQUENCE_LENGTH)
        votes = deque(maxlen=VOTE_WINDOW)
        faces, persons = [], []
        frame_idx = 0
        last_unknown_ts = last_sample_ts = last_hb = 0.0
        last_alert_ts = last_unknown_log = 0.0
        new_since_pred = sus_count = 0
        prob = None
        log.info("[cam %s] worker started (%s)", self.camera_id, self.camera_name)

        while not self._stop_evt.is_set():
            cap = self._open()
            if cap is None:
                log.warning("[cam %s] cannot open stream, retrying in 5s", self.camera_id)
                self._heartbeat("OFFLINE")
                self._stop_evt.wait(5)
                continue
            fps = cap.get(cv2.CAP_PROP_FPS) or 25
            self._heartbeat("ONLINE")
            last_hb = time.time()

            while not self._stop_evt.is_set():
                t0 = time.time()
                ok, frame = cap.read()
                if not ok:
                    if self.is_file:                       # loop demo videos
                        cap.set(cv2.CAP_PROP_POS_FRAMES, 0)
                        continue
                    log.warning("[cam %s] lost stream, reconnecting", self.camera_id)
                    self._heartbeat("OFFLINE")
                    break
                h, w = frame.shape[:2]
                if w > MAX_WIDTH:
                    frame = cv2.resize(frame, (MAX_WIDTH, int(h * MAX_WIDTH / w)))
                now = time.time()
                frame_idx += 1

                # ---- Stage 1: face detection + mask compliance + recognition ----
                if frame_idx % config.DETECT_EVERY == 0:
                    gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
                    faces = []
                    for box in detector.detect(gray):
                        crop_face = detector.crop(gray, box)
                        name, dist = self.face_store.recognize(self.owner_id, crop_face)
                        if name is None and not detector.has_eyes(gray, box):
                            continue                       # no eyes -> Haar false positive, ignore
                        
                        # Face Mask compliance analysis
                        bx, by, bw, bh = box
                        face_bgr = frame[max(by, 0):by + bh, max(bx, 0):bx + bw]
                        is_mask, mask_label, mask_conf = mask_detector.detect_mask(face_bgr)
                        faces.append({
                            "box": box,
                            "name": name,
                            "dist": dist,
                            "mask": mask_label,
                            "mask_conf": mask_conf
                        })
                    if hog is not None and frame_idx % (config.DETECT_EVERY * 2) == 0:
                        rects, weights = hog.detectMultiScale(frame, winStride=(8, 8), padding=(8, 8), scale=1.05)
                        persons = [tuple(int(v) for v in r) for r, wgt in zip(rects, np.ravel(weights)) if wgt > 0.5]
                    unknown_face = any(f["name"] is None for f in faces)
                    authorised_seen = any(f["name"] is not None for f in faces)
                    votes.append(unknown_face or (bool(persons) and not authorised_seen and not faces))
                    unknown_present = sum(votes) >= VOTE_NEEDED   # filters one-off Haar false positives
                    if unknown_present:
                        last_unknown_ts = now
                        if now - last_unknown_log >= config.UNKNOWN_LOG_COOLDOWN:
                            last_unknown_log = now
                            self._send_alert("Unknown Person", "warning",
                                             f"Unrecognised person detected on {self.camera_name}",
                                             0.0, self._annotate(frame.copy(), faces, persons, prob, predictor))

                # ---- Stage 2: behaviour analysis (only while an unknown person is present) ----
                if now - last_unknown_ts < 5.0:
                    if now - last_sample_ts >= config.SAMPLE_INTERVAL:
                        last_sample_ts = now
                        buffer.append(preprocess_frame(frame))
                        new_since_pred += 1
                    if len(buffer) == config.SEQUENCE_LENGTH and new_since_pred >= 5:
                        new_since_pred = 0
                        prob = predictor.predict(np.stack(buffer))
                        sus_count = sus_count + 1 if prob >= config.SUSPICIOUS_THRESHOLD else 0
                        self.last_behavior = prob
                else:
                    buffer.clear()
                    new_since_pred = sus_count = 0
                    prob = None

                # ---- draw overlay + publish frame to /stream ----
                annotated = self._annotate(frame, faces, persons, prob, predictor)
                ok2, buf = cv2.imencode(".jpg", annotated, [cv2.IMWRITE_JPEG_QUALITY, 70])
                if ok2:
                    with self._cond:
                        self._jpeg = buf.tobytes()
                        self._cond.notify_all()

                # ---- Stage 3: dual verification -> alert ----
                if sus_count >= config.CONFIRM_WINDOWS and now - last_alert_ts >= config.ALERT_COOLDOWN:
                    last_alert_ts = now
                    sus_count = 0
                    self._send_alert("Intruder Detected", "critical",
                                     f"Unauthorised person showing suspicious behaviour on {self.camera_name} "
                                     f"(confidence {prob:.0%})", prob, annotated)

                if now - last_hb >= 10:
                    last_hb = now
                    self._heartbeat("ONLINE")

                if self.is_file:                           # play demo files at real speed
                    time.sleep(max(0.0, 1.0 / fps - (time.time() - t0)))
            cap.release()

        log.info("[cam %s] worker stopped", self.camera_id)

    # ------------------------------------------------------------------ drawing
    def _annotate(self, frame, faces, persons, prob, predictor):
        for (x, y, w, h) in persons:
            cv2.rectangle(frame, (x, y), (x + w, y + h), ORANGE, 1)
        for f in faces:
            x, y, w, h = f["box"]
            colour = GREEN if f["name"] else RED
            base_label = f["name"] if f["name"] else "UNKNOWN"
            mask_info = f.get("mask", "")
            label = f"{base_label} ({mask_info})" if mask_info else base_label
            cv2.rectangle(frame, (x, y), (x + w, y + h), colour, 2)
            cv2.putText(frame, label, (x, max(y - 8, 12)), cv2.FONT_HERSHEY_SIMPLEX, 0.55, colour, 2)

        # Behaviour status
        if prob is None:
            text, colour = "Behaviour: idle", WHITE
        elif prob >= config.SUSPICIOUS_THRESHOLD:
            text, colour = f"Behaviour: SUSPICIOUS {prob:.0%}", RED
        else:
            text, colour = f"Behaviour: normal {prob:.0%}", GREEN
        if getattr(predictor, "mode", "") == "heuristic":
            text += " [demo heuristic]"
        cv2.putText(frame, text, (8, 22), cv2.FONT_HERSHEY_SIMPLEX, 0.55, colour, 2)

        # Acoustic / Sound status
        from audio_detector import get_sound_monitor
        sm = get_sound_monitor(self.camera_id, self.camera_name)
        if sm.latest_event in ("glass_breaking", "gunshot"):
            snd_txt, snd_col = f"Audio: ALERT {sm.latest_event.upper()} ({sm.latest_confidence:.0%})", RED
        else:
            snd_txt, snd_col = "Audio: Normal (Mel-128)", (180, 220, 180)
        cv2.putText(frame, snd_txt, (8, 44), cv2.FONT_HERSHEY_SIMPLEX, 0.5, snd_col, 2)

        cv2.putText(frame, f"{self.camera_name}  {datetime.now():%Y-%m-%d %H:%M:%S}",
                    (8, frame.shape[0] - 10), cv2.FONT_HERSHEY_SIMPLEX, 0.5, WHITE, 1)
        return frame
