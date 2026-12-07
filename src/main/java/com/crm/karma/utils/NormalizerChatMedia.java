package com.crm.karma.utils;

import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

/**
 * Validates and normalizes base64 data URLs for chat media attachments (images and audio).
 */
public final class NormalizerChatMedia {

  public static final int MAX_IMAGE_LENGTH = 1_500_000;
  public static final int MAX_AUDIO_LENGTH = 4_000_000;

  private static final Pattern IMAGE_DATA_URL = Pattern.compile(
    "^data:image/(png|jpe?g|webp|gif);base64,[A-Za-z0-9+/=\\r\\n]+$"
  );

  private static final Pattern AUDIO_DATA_URL = Pattern.compile(
    "^data:audio/(mpeg|mp3|ogg|wav|webm|mp4|x-m4a|aac)(;codecs=[^;]+)?;base64,[A-Za-z0-9+/=\\r\\n]+$"
  );

  private NormalizerChatMedia() {
  }

  /**
   * Validates and normalizes an image base64 data URL for chat messages.
   *
   * @param image raw image data URL, or null/blank when omitted
   * @return whitespace-stripped image data URL, or null when input is blank
   * @throws ResponseStatusException BAD_REQUEST if image exceeds size limit or has an unsupported format
   */
  public static String normalizeImage(String image) {
    return normalize(image, MAX_IMAGE_LENGTH, IMAGE_DATA_URL, "Image is too large", "Invalid image format");
  }

  /**
   * Validates and normalizes an audio base64 data URL for chat messages.
   *
   * @param audio raw audio data URL, or null/blank when omitted
   * @return whitespace-stripped audio data URL, or null when input is blank
   * @throws ResponseStatusException BAD_REQUEST if audio exceeds size limit or has an unsupported format
   */
  public static String normalizeAudio(String audio) {
    return normalize(audio, MAX_AUDIO_LENGTH, AUDIO_DATA_URL, "Audio is too large", "Invalid audio format");
  }

  private static String normalize(
    String raw,
    int maxLength,
    Pattern pattern,
    String tooLargeMessage,
    String invalidFormatMessage
  ) {
    if (!StringUtils.hasText(raw)) {
      return null;
    }

    String trimmed = raw.trim();
    if (trimmed.length() > maxLength) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, tooLargeMessage);
    }

    if (!pattern.matcher(trimmed).matches()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, invalidFormatMessage);
    }

    return trimmed.replaceAll("\\s", "");
  }
}

