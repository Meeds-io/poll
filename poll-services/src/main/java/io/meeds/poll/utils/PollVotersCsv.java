/*
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 * 
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.poll.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;

/**
 * The rules of the file that lists the voters of a poll, the same as the
 * participants of an event in agenda: it is written one line at a time, so
 * that the caller never holds the whole file.
 */
public final class PollVotersCsv {

  /** Starts the file, so that a spreadsheet reads it as UTF-8. */
  public static final String  BYTE_ORDER_MARK        = "\uFEFF";

  /** Ends each line of the file. */
  public static final String  LINE_SEPARATOR         = "\r\n";

  /** The longest question kept in the name of the file, in characters. */
  public static final int     FILE_NAME_QUESTION_MAX = 100;

  /** The characters a spreadsheet reads as the start of a formula. */
  private static final String FORMULA_STARTS         = "=+-@\t\r";

  private PollVotersCsv() {
  }

  /**
   * @param cells the cells of one line
   * @return the line as written in the file, its line separator included
   */
  public static String line(List<String> cells) {
    return cells.stream().map(PollVotersCsv::cell).collect(Collectors.joining(",", "", LINE_SEPARATOR));
  }

  /**
   * @param value the text of a cell, null for an empty one
   * @return the cell as written in the file: neutralised when it would start a
   *         formula, then quoted, its quotes doubled
   */
  public static String cell(String value) {
    String text = value == null ? "" : value;
    if (!text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0) {
      text = "'" + text;
    }
    return "\"" + text.replace("\"", "\"\"") + "\"";
  }

  /**
   * @param html a text that may hold HTML, such as a question or an option
   * @return its text, without any tag
   */
  public static String plainText(String html) {
    return html == null ? "" : Jsoup.parse(html).text();
  }

  /**
   * @param exportDay the day of the export
   * @param question the question of the poll, which may hold HTML
   * @param suffix the end of the name, before its extension
   * @return {@code YYYYMMDD_<question>_<suffix>.csv}, where the question keeps
   *         only letters of any script, digits, spaces, "-" and "_" (nothing
   *         that could end the header of the download), cut to
   *         {@value #FILE_NAME_QUESTION_MAX} characters
   */
  public static String fileName(LocalDate exportDay, String question, String suffix) {
    return exportDay.format(DateTimeFormatter.BASIC_ISO_DATE) + "_" + cleanQuestion(question) + "_" + suffix + ".csv";
  }

  private static String cleanQuestion(String question) {
    StringBuilder cleaned = new StringBuilder();
    plainText(question).codePoints().filter(PollVotersCsv::isKeptInFileName).forEach(cleaned::appendCodePoint);
    String text = cleaned.toString().strip();
    int end = text.offsetByCodePoints(0, Math.min(FILE_NAME_QUESTION_MAX, text.codePointCount(0, text.length())));
    return StringUtils.stripEnd(text.substring(0, end), null);
  }

  private static boolean isKeptInFileName(int codePoint) {
    // The marks stay with their letters: without them a word of Hindi or Thai is not the same word
    int type = Character.getType(codePoint);
    return Character.isLetterOrDigit(codePoint) || codePoint == ' ' || codePoint == '-' || codePoint == '_'
        || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK;
  }
}
