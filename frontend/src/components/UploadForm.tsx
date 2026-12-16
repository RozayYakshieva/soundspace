import { useState, useRef } from "react";
import { uploadTrack, ApiError } from "../api";
import { Field } from "./Field";
import { AlertIcon, SpinnerIcon, UploadIcon } from "../icons";

interface UploadFormProps {
    onSuccess: () => void;
}

export function UploadForm({ onSuccess }: UploadFormProps) {
    const [title, setTitle] = useState("");
    const [author, setAuthor] = useState("");
    const [file, setFile] = useState<File | null>(null);
    const [fileName, setFileName] = useState("");
    const [errors, setErrors] = useState<Record<string, string>>({});
    const [formError, setFormError] = useState("");
    const [isUploading, setIsUploading] = useState(false);
    const fileInputRef = useRef<HTMLInputElement>(null);

    const clearField = (key: string) => {
        setFormError("");
        setErrors((prev) => {
            if (!prev[key]) return prev;
            const next = { ...prev };
            delete next[key];
            return next;
        });
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        if (isUploading) return;
        setFormError("");
        setErrors({});

        if (!file) {
            setErrors({ file: "Please choose a file" });
            return;
        }

        setIsUploading(true);
        try {
            // Debug: log what we're sending
            console.log("Uploading:", { fileName: file.name, fileSize: file.size, title, author });

            await uploadTrack(file, title.trim(), author.trim());

            // Success → reset + close + notify
            setTitle("");
            setAuthor("");
            setFile(null);
            setFileName("");
            setErrors({});
            setFormError("");
            if (fileInputRef.current) fileInputRef.current.value = "";
            onSuccess();
        } catch (err) {
            console.error("Upload error:", err);
            if (err instanceof ApiError) {
                if (err.status === 0) {
                    setFormError(err.errors.network || "Could not reach the server.");
                } else {
                    const fieldErrs: Record<string, string> = {};
                    let banner = "";
                    for (const [key, message] of Object.entries(err.errors)) {
                        if (key === "title" || key === "author" || key === "file") {
                            fieldErrs[key] = message;
                        } else {
                            banner ||= message;
                        }
                    }
                    setErrors(fieldErrs);
                    const hasField = Object.keys(fieldErrs).length > 0;
                    setFormError(banner || (hasField ? "" : "Upload failed. Please try again."));
                }
            } else {
                setFormError("Upload failed. Please try again.");
            }
        } finally {
            setIsUploading(false);
        }
    };

    const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        const selectedFile = e.target.files?.[0] || null;
        setFile(selectedFile);
        setFileName(selectedFile ? selectedFile.name : "");
        clearField("file");
    };

    const handleFilePickerClick = () => {
        fileInputRef.current?.click();
    };

    return (
        <form className="form" onSubmit={handleSubmit} noValidate>
            {formError && (
                <div className="form-alert" role="alert">
                    <AlertIcon size={18} />
                    <span>{formError}</span>
                </div>
            )}

            <Field
                id="track-title"
                label="Track title"
                value={title}
                onChange={(v) => { setTitle(v); clearField("title"); }}
                error={errors.title}
                placeholder="Enter track title"
            />

            <Field
                id="track-author"
                label="Author"
                value={author}
                onChange={(v) => { setAuthor(v); clearField("author"); }}
                error={errors.author}
                placeholder="Enter author name"
            />

            <div className={`field ${errors.file ? "field--error" : ""}`} style={{ minWidth: 0 }}>
                <label className="field__label" htmlFor="track-file">Audio file</label>
                <div className="field__box" style={{ display: "flex", gap: "8px", alignItems: "center", minWidth: 0 }}>
                    <button
                        type="button"
                        onClick={handleFilePickerClick}
                        style={{
                            padding: "8px 16px",
                            borderRadius: "8px",
                            border: "1px solid var(--line)",
                            background: "var(--surface-2)",
                            color: "var(--text)",
                            cursor: "pointer",
                            fontSize: "14px",
                            whiteSpace: "nowrap",
                            flexShrink: 0,
                        }}
                    >
                        Choose file
                    </button>
                    <span
                        title={fileName || undefined}
                        style={{
                            color: "var(--muted)",
                            fontSize: "14px",
                            overflow: "hidden",
                            textOverflow: "ellipsis",
                            whiteSpace: "nowrap",
                            flex: 1,
                            minWidth: 0,
                            maxWidth: "100%",
                        }}
                    >
            {fileName || "No file chosen"}
        </span>
                    <input
                        id="track-file"
                        type="file"
                        accept=".mp3,.wav,audio/mpeg,audio/wav"
                        onChange={handleFileChange}
                        ref={fileInputRef}
                        style={{ display: "none" }}
                        aria-invalid={errors.file ? true : undefined}
                        aria-describedby={errors.file ? "track-file-error" : undefined}
                    />
                </div>
                {errors.file && (
                    <p className="field__error" id="track-file-error" role="alert">
                        {errors.file}
                    </p>
                )}
                <p className="field__hint">Supported formats: MP3, WAV. Max size: 50 MB.</p>
            </div>

            <button type="submit" className="btn btn--primary" disabled={isUploading} aria-busy={isUploading}>
                {isUploading ? (
                    <>
                        <SpinnerIcon size={18} /> Uploading…
                    </>
                ) : (
                    <>
                        <UploadIcon size={18} /> Upload track
                    </>
                )}
            </button>
        </form>
    );
}