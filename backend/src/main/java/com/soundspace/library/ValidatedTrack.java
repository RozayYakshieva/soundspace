package com.soundspace.library;

/** Проверенные данные: название и автор уже без пробелов по краям. */
public record ValidatedTrack(String title, String author, AudioFormat format) {
}
