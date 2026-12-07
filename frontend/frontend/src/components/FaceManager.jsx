import { useEffect, useRef, useState } from "react";
import { UserPlus, Trash2, Users, Plus } from "lucide-react";
import { aiApi } from "../services/api";

/** Enrol authorised people. Photos are sent to the AI service, which learns their faces (LBPH). */
function FaceManager() {
  const [isOpen, setIsOpen] = useState(false);
  const [people, setPeople] = useState([]);
  const [name, setName] = useState("");
  const [files, setFiles] = useState([]);
  const [previews, setPreviews] = useState([]);
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState({ text: "", error: false });
  const previewUrlsRef = useRef([]);

  const revokePreviews = () => {
    previewUrlsRef.current.forEach((url) => URL.revokeObjectURL(url));
    previewUrlsRef.current = [];
  };

  useEffect(() => {
    return () => revokePreviews();
  }, []);

  const load = async () => {
    try {
      const res = await aiApi.get("/faces");
      setPeople(res.data || []);
    } catch {
      setMsg({ text: "AI service not reachable (is python/app.py running?).", error: true });
    }
  };

  useEffect(() => {
    if (!isOpen) return undefined;
    let cancelled = false;
    aiApi
      .get("/faces")
      .then((res) => !cancelled && setPeople(res.data || []))
      .catch(() => !cancelled && setMsg({ text: "AI service not reachable (is python/app.py running?).", error: true }));
    return () => {
      cancelled = true;
    };
  }, [isOpen]);

  const handleFileChange = (e) => {
    const selected = Array.from(e.target.files || []);
    revokePreviews();
    const nextPreviews = selected.map((file) => {
      const url = URL.createObjectURL(file);
      previewUrlsRef.current.push(url);
      return { name: file.name, url };
    });
    setFiles(selected);
    setPreviews(nextPreviews);
  };

  const handleUpload = async (e) => {
    e.preventDefault();
    if (!name.trim() || files.length === 0) {
      setMsg({ text: "Enter a name and choose 3-5 clear, front-facing photos.", error: true });
      return;
    }
    const form = new FormData();
    form.append("name", name.trim());
    files.forEach((f) => form.append("images", f));
    setBusy(true);
    setMsg({ text: "", error: false });
    try {
      const res = await aiApi.post("/faces", form);
      setMsg({ text: `Saved ${res.data.facesSaved} face sample(s) for ${res.data.name}.`, error: false });
      setName("");
      setFiles([]);
      revokePreviews();
      setPreviews([]);
      e.target.reset();
      load();
    } catch (err) {
      setMsg({ text: err.response?.data?.error || "Upload failed.", error: true });
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (personName) => {
    if (!window.confirm(`Remove ${personName} from authorised people?`)) return;
    await aiApi.delete(`/faces/${encodeURIComponent(personName)}`);
    load();
  };

  return (
    <div className="collapsible-panel">
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        className="collapsible-trigger"
      >
        <div className="collapsible-trigger-left">
          <div className="collapsible-icon-box">
            <Users size={14} />
          </div>
          <div>
            <h3 className="collapsible-title">Authorised People</h3>
            <p className="collapsible-subtitle">
              Enrolled faces are verified as known; everyone else is flagged unknown.
            </p>
          </div>
        </div>
        <div className={`collapsible-toggle-indicator ${isOpen ? "open" : ""}`}>
          <Plus size={13} />
        </div>
      </button>

      {isOpen && (
        <div className="collapsible-body">
          <form onSubmit={handleUpload} className="face-upload-form">
            <input
              className="input-control face-name-input"
              placeholder="Person name (e.g. Rahul)"
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
            <input
              type="file"
              accept="image/*"
              multiple
              onChange={handleFileChange}
              className="face-file-input"
            />
            <button type="submit" className="btn-primary" disabled={busy}>
              <UserPlus size={14} />
              <span>{busy ? "Learning..." : "Enrol"}</span>
            </button>
          </form>

          {previews.length > 0 && (
            <div className="face-preview-strip">
              {previews.map((item, idx) => (
                <img
                  key={`${item.name}-${idx}`}
                  src={item.url}
                  alt={item.name}
                  className="face-preview-thumb"
                />
              ))}
            </div>
          )}

          {msg.text && (
            <div className={msg.error ? "inline-feedback-error" : "inline-feedback-success"}>
              <span>{msg.text}</span>
            </div>
          )}

          <div className="face-roster">
            {people.length === 0 ? (
              <span className="face-person-samples">
                No one enrolled yet — every face will be treated as unknown.
              </span>
            ) : (
              people.map((p) => (
                <div key={p.name} className="face-person-card">
                  <div className="face-person-info">
                    <div className="face-person-avatar">
                      {p.name?.charAt(0)?.toUpperCase() || "?"}
                    </div>
                    <div className="face-person-meta">
                      <span className="face-person-name">{p.name}</span>
                      <span className="face-person-samples">{p.samples} sample(s)</span>
                    </div>
                  </div>
                  <button
                    type="button"
                    className="btn-icon-delete"
                    onClick={() => handleDelete(p.name)}
                    title={`Remove ${p.name}`}
                    aria-label={`Remove ${p.name}`}
                  >
                    <Trash2 size={13} />
                  </button>
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
}

export default FaceManager;
