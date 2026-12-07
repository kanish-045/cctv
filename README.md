# SentinelCCTV – Real-Time Intruder Detection (Haar Cascade + LRCN)

Implementation of the paper *"Advanced Real-Time Intruder Detection System Using Multimodal Deep Learning"*.

```
Camera (IP webcam / RTSP / laptop webcam / demo video)
      │
      ▼
python/  (AI service, port 5000)                         ← the paper's pipeline
  1. Haar Cascade face detection
  2. Face recognition (LBPH) → authorised person or UNKNOWN
  3. Unknown → LRCN (TimeDistributed CNN + LSTM) on 20 frames of 64×64 → normal / suspicious
  4. Unauthorised AND suspicious (confirmed twice) → screenshot + alert
      │  X-API-Key
      ▼
cctvBackend/  (Spring Boot, port 8080)
  JWT login · per-user cameras · stores alerts + screenshots
  → e-mail with screenshot (SMTP) + SMS (Twilio)
      │
      ▼
frontend/frontend/  (React, port 5173)  live annotated video, alert log with images, enrol authorised faces
```

## 1. Requirements
* Java 21, MySQL 8 · Node 18+ · **Python 3.10 – 3.12** (TensorFlow does not support 3.13 yet)

## 2. Setup (one time)

**Backend**
```
cd cctvBackend
copy secrets.properties.example secrets.properties      (Linux/Mac: cp)
```
Edit `secrets.properties`: MySQL password, Gmail app-password (SMTP), Twilio SID/token/number.
Leave SMTP/Twilio lines out and the system still works – it just skips those notifications.
The database `cctv_db` is created automatically.

**Python AI service**
```
cd python
python -m venv venv
venv\Scripts\activate            (Linux/Mac: source venv/bin/activate)
pip install -r requirements.txt
copy .env.example .env           (Linux/Mac: cp)
```
`JWT_SECRET` and `AI_API_KEY` in `python/.env` **must equal** `app.jwt.secret` / `app.ai.api-key`
(defaults already match; change both for real use – put them in `secrets.properties` on the Java side).

**Frontend**
```
cd frontend/frontend
npm install
```

## 3. Train the LRCN model (needed for the paper's behaviour analysis)
Put videos in:
```
python/dataset/normal/       walking, standing, sitting …
python/dataset/suspicious/   fighting, forced entry, burglary, assault …
```
Suggested public datasets (check each licence/download page): **UCF-Crime** (burglary, robbery, fighting, assault,
vandalism + normal videos), **RWF-2000** (fight / non-fight), **UCF101/UCF50** (normal activities).
You can also record your own clips with a webcam.
```
cd python
pip install -r requirements-train.txt
python train_lrcn.py --data dataset                          # short clips
python train_lrcn.py --data dataset --clips-per-video 8      # long videos (UCF-Crime)
```
Creates `python/models/`: `lrcn.keras`, `accuracy_loss.png`, `confusion_matrix.png`, `report.txt`
(75 % / 25 % split, early stopping – exactly the figures/tables for your paper; use **your** numbers).

> **No model yet?** The service still runs in *heuristic demo mode* (large fast motion = "suspicious") and says so on the
> video overlay and in `/health`. This is only for demos – train the LRCN for real use.

## 4. Run (3 terminals, in this order)
```
1) cd cctvBackend && mvnw spring-boot:run          (Linux/Mac: ./mvnw spring-boot:run)
2) cd python && python app.py
3) cd frontend/frontend && npm run dev             → http://localhost:5173
```
1. Register → log in.
2. **Authorised People** panel → enter a name + 3–5 clear front-facing photos → *Enrol*.
3. **Connect New CCTV Stream** → one of:
   * `http://192.168.x.x:8080/video` (Android "IP Webcam" app)  ·  `rtsp://user:pass@ip:554/stream`
   * `0` = webcam of the PC that runs the Python service
   * `sample:demo.mp4` = a video file placed in `python/samples/` (loops – great for testing/demos)
4. Walk in front of the camera as an enrolled person → green box, no alert.
   Let an unknown person in → red **UNKNOWN** box, a *warning* log, and if behaviour is classified suspicious
   twice in a row → **critical alert** + screenshot + e-mail + SMS.

## 5. What was changed vs. your original project
| Area | Change |
|---|---|
| `python/` | `server.py` stub replaced by a full AI service (workers per camera, MJPEG stream, face store, LRCN, alerts, heartbeats, auto-restore after restart) + `train_lrcn.py` |
| Security | JWT login, BCrypt passwords, route protection, CORS limited to the frontend, API-key between services, cameras/alerts isolated per user, screenshots only for their owner |
| Backend | Alert now linked to camera, stores screenshot + confidence; e-mail (SMTP) and Twilio SMS; cameras go OFFLINE when heartbeats stop; delete camera also removes its alerts |
| Frontend | Real live feed instead of placeholder image, alert screenshots, face-enrolment panel, protected routes, token handling |

## 6. Tuning (`python/.env`)
`FACE_THRESHOLD` (lower = stricter recognition), `SUSPICIOUS_THRESHOLD`, `CONFIRM_WINDOWS`, `ALERT_COOLDOWN`, `DETECT_EVERY` (raise it on slow PCs).

## 7. Known limits (also worth stating in the paper)
* Haar Cascade detects frontal faces only; LBPH recognition is sensitive to lighting – enrol photos in the lighting of the camera.
  For higher accuracy swap in a deep face model (e.g. InsightFace) in `face_manager.py`.
* If an intruder shows no face (mask/back to camera) the optional HOG person detector (`USE_PERSON_DETECTOR`) still treats them as unknown.
* LRCN accuracy depends entirely on the training data; evaluate on videos from your own camera before trusting alerts.
* `?token=` in image/stream URLs is used because `<img>` cannot send headers; use HTTPS when exposing this beyond your LAN.
