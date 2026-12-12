package com.soundspace.library;

import org.springframework.stereotype.Component;

import static com.soundspace.library.ValidationException.Kind.*;

@Component
public class TrackUploadValidator {

    static final int MAX_TITLE_LENGTH = 100;
    static final int MAX_AUTHOR_LENGTH = 50;
    static final long MAX_AUDIO_BYTES = 50_000_000L;

    public ValidatedTrack validate(String title, String author, String filename, long fileSize) {
        String cleanTitle = clean(title);
        if (cleanTitle.isEmpty()) {
            throw new ValidationException(INVALID_FIELD, "title", "Укажите название трека");
        }
        if (length(cleanTitle) > MAX_TITLE_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "title", "Название не должно превышать 100 символов");
        }

        String cleanAuthor = clean(author);
        if (cleanAuthor.isEmpty()) {
            throw new ValidationException(INVALID_FIELD, "author", "Укажите автора трека");
        }
        if (length(cleanAuthor) > MAX_AUTHOR_LENGTH) {
            throw new ValidationException(INVALID_FIELD, "author", "Имя автора не должно превышать 50 символов");
        }

        if (filename == null || filename.isBlank()) {
            throw new ValidationException(INVALID_FIELD, "audio", "Выберите аудиофайл");
        }

        AudioFormat format = AudioFormat.fromFilename(filename)
                .orElseThrow(() -> new ValidationException(UNSUPPORTED_FORMAT, "audio", "Неподдерживаемый формат файла"));

        if (fileSize > MAX_AUDIO_BYTES) {
            throw new ValidationException(FILE_TOO_LARGE, "audio", "Размер файла превышает 50 МБ");
        }
        if (fileSize <= 0) {
            throw new ValidationException(INVALID_FIELD, "audio", "Файл пуст");
        }

        return new ValidatedTrack(cleanTitle, cleanAuthor, format);
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        boolean blank = value.codePoints()
                .allMatch(cp -> Character.isWhitespace(cp) || Character.isSpaceChar(cp));
        return blank ? "" : value.strip();
    }

    private static int length(String s) {
        return s.codePointCount(0, s.length());
    }
}
