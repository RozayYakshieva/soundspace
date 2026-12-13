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
    const [errors, setErrors] = useState<Record<string, string>>({});
    const [isUploading, setIsUploading] = useState(false);
    const [networkError, setNetworkError] = useState<string | null>(null);
    const fileInputRef = useRef<HTMLInputElement>(null);

    const MAX_TITLE_LENGTH = 100;
    const MAX_AUTHOR_LENGTH = 50;
    const MAX_FILE_SIZE = 50_000_000; // 50 MB

    const validate = (): boolean => {
        const newErrors: Record<string, string> = {};
        const cleanTitle = title.trim();

        if (!cleanTitle) {
            newErrors.title = "Укажите название трека";
        } else if ([...cleanTitle].length > MAX_TITLE_LENGTH) {
            newErrors.title = "Название не должно превышать 100 символов";
        }

        const cleanAuthor = author.trim();
        if (!cleanAuthor) {
            newErrors.author = "Укажите автора трека";
        } else if ([...cleanAuthor].length > MAX_AUTHOR_LENGTH) {
            newErrors.author = "Имя автора не должно превышать 50 символов";
        }

        if (!file) {
            newErrors.file = "Выберите файл";
        } else if (file.size > MAX_FILE_SIZE) {
            newErrors.file = "Размер файла превышает 50 МБ";
        } else if (!/\.(mp3|wav)$/i.test(file.name)) {
            newErrors.file = "Неподдерживаемый формат файла";
        } else if (file.size === 0) {
            newErrors.file = "Файл пуст";
        }

        setErrors(newErrors);
        return Object.keys(newErrors).length === 0;
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setNetworkError(null);

        if (!validate()) return;
        if (!file) return;

        setIsUploading(true);
        try {
            await uploadTrack(file, title.trim(), author.trim());

            // Reset form on success
            setTitle("");
            setAuthor("");
            setFile(null);
            setErrors({});
            if (fileInputRef.current) fileInputRef.current.value = "";

            onSuccess();
        } catch (err) {
            if (err instanceof ApiError) {
                if (err.status === 0) {
                    setNetworkError(err.errors.network || "Ошибка сети");
                } else {
                    // Keep form open and show backend validation errors
                    setErrors(err.errors);
                }
            } else {
                setNetworkError("Произошла неизвестная ошибка");
            }
        } finally {
            setIsUploading(false);
        }
    };

    const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        const selectedFile = e.target.files?.[0] || null;
        setFile(selectedFile);
        if (errors.file) {
            setErrors((prev) => {
                const next = { ...prev };
                delete next.file;
                return next;
            });
        }
    };

    return (
        <form className="form" onSubmit={handleSubmit} noValidate>
            {networkError && (
                <div className="form-alert" role="alert">
                    <AlertIcon size={18} />
                    <span>{networkError}</span>
                </div>
            )}

            <Field
                id="track-title"
                label="Название трека"
                value={title}
                onChange={setTitle}
                error={errors.title}
                placeholder="Введите название"
            />

            <Field
                id="track-author"
                label="Автор"
                value={author}
                onChange={setAuthor}
                error={errors.author}
                placeholder="Введите имя автора"
            />

            <div className={`field ${errors.file ? "field--error" : ""}`}>
                <label className="field__label" htmlFor="track-file">
                    Аудиофайл
                </label>
                <div className="field__box">
                    <input
                        id="track-file"
                        type="file"
                        accept=".mp3,.wav,audio/mpeg,audio/wav"
                        onChange={handleFileChange}
                        ref={fileInputRef}
                        className="field__input"
                        aria-invalid={errors.file ? true : undefined}
                        aria-describedby={errors.file ? "track-file-error" : undefined}
                    />
                </div>
                {errors.file && (
                    <p className="field__error" id="track-file-error" role="alert">
                        {errors.file}
                    </p>
                )}
                <p className="field__hint">Поддерживаемые форматы: MP3, WAV. Максимальный размер: 50 МБ.</p>
            </div>

            <button
                type="submit"
                className="btn btn--primary"
                disabled={isUploading}
                aria-busy={isUploading}
            >
                {isUploading ? <SpinnerIcon size={18} /> : <UploadIcon size={18} />}
                {isUploading ? "Загрузка..." : "Загрузить трек"}
            </button>
        </form>
    );
}