package com.stt.portfolio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class StockFileWriter {

	private StockFileWriter() {
	}

	static void insertCsvStock(Path path, String ticker, String name, String sector,
	                           String type, int priceDivider, String ccy, String country)
			throws IOException {
		String contents = Files.exists(path) ? Files.readString(path, StandardCharsets.UTF_8) : "";
		String line = sector + " ; " + type + " ; " + ticker + " ; " + name + " ; " +
				priceDivider + " ; " + ccy + " ; " + country;
		writeAtomically(path, insertCsvRecord(contents, line, sector, ticker));
	}

	static void insertNordnetStock(Path path, String ticker, String name) throws IOException {
		String contents = Files.exists(path) ? Files.readString(path, StandardCharsets.UTF_8) : "";
		writeAtomically(path, upsertNordnetRecord(contents, ticker + " " + name, ticker, name));
	}

	static String insertCsvRecord(String contents, String newLine, String sector, String ticker) {
		List<Line> lines = splitLines(contents);
		int firstInSector = -1;
		int lastInSector = -1;

		for (int i = 0; i < lines.size(); i++) {
			String[] fields = lines.get(i).text.split(";", -1);
			if (fields.length < 4 || !fields[0].trim().equalsIgnoreCase(sector.trim())) {
				continue;
			}
			if (firstInSector < 0) {
				firstInSector = i;
			}
			lastInSector = i;
			if (ticker.compareToIgnoreCase(fields[2].trim()) < 0) {
				return insertAt(lines, i, newLine);
			}
		}

		return insertAt(lines, firstInSector < 0 ? lines.size() : lastInSector + 1, newLine);
	}

	static String insertNordnetRecord(String contents, String newLine, String ticker) {
		List<Line> lines = splitLines(contents);
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).text.trim().equalsIgnoreCase(newLine.trim())) {
				return contents;
			}
			String existingTicker = firstToken(lines.get(i).text);
			if (existingTicker != null && ticker.compareToIgnoreCase(existingTicker) < 0) {
				return insertAt(lines, i, newLine);
			}
		}
		return insertAt(lines, lines.size(), newLine);
	}

	static String upsertNordnetRecord(String contents, String newLine, String ticker, String name) {
		List<Line> lines = splitLines(contents);
		StringBuilder retainedLines = new StringBuilder();
		for (Line line : lines) {
			String trimmed = line.text.trim();
			int whitespace = 0;
			while (whitespace < trimmed.length()
					&& !Character.isWhitespace(trimmed.charAt(whitespace))) {
				whitespace++;
			}
			if (!trimmed.startsWith("#") && whitespace < trimmed.length()
					&& trimmed.substring(whitespace).trim().equalsIgnoreCase(name.trim())) {
				continue;
			}
			retainedLines.append(line.text).append(line.ending);
		}
		return insertNordnetRecord(retainedLines.toString(), newLine, ticker);
	}

	private static String firstToken(String line) {
		String trimmed = line.trim();
		if (trimmed.isEmpty() || trimmed.startsWith("#")) {
			return null;
		}
		int whitespace = 0;
		while (whitespace < trimmed.length() && !Character.isWhitespace(trimmed.charAt(whitespace))) {
			whitespace++;
		}
		return trimmed.substring(0, whitespace);
	}

	private static List<Line> splitLines(String contents) {
		List<Line> lines = new ArrayList<>();
		int start = 0;
		for (int i = 0; i < contents.length(); i++) {
			if (contents.charAt(i) == '\n') {
				int textEnd = i > start && contents.charAt(i - 1) == '\r' ? i - 1 : i;
				String ending = textEnd < i ? "\r\n" : "\n";
				lines.add(new Line(contents.substring(start, textEnd), ending));
				start = i + 1;
			}
		}
		if (start < contents.length()) {
			lines.add(new Line(contents.substring(start), ""));
		}
		return lines;
	}

	private static String insertAt(List<Line> lines, int index, String newLine) {
		String lineEnding = findLineEnding(lines, index);
		StringBuilder result = new StringBuilder();
		for (int i = 0; i < index; i++) {
			result.append(lines.get(i).text).append(lines.get(i).ending);
		}

		if (index == lines.size() && !lines.isEmpty()
				&& lines.get(lines.size() - 1).ending.isEmpty()) {
			result.append(lineEnding);
		}
		result.append(newLine).append(lineEnding);

		for (int i = index; i < lines.size(); i++) {
			result.append(lines.get(i).text).append(lines.get(i).ending);
		}
		return result.toString();
	}

	private static String findLineEnding(List<Line> lines, int index) {
		if (index < lines.size() && !lines.get(index).ending.isEmpty()) {
			return lines.get(index).ending;
		}
		for (int i = Math.min(index - 1, lines.size() - 1); i >= 0; i--) {
			if (!lines.get(i).ending.isEmpty()) {
				return lines.get(i).ending;
			}
		}
		return System.lineSeparator();
	}

	private static void writeAtomically(Path path, String contents) throws IOException {
		Path absolutePath = path.toAbsolutePath();
		Path parent = absolutePath.getParent();
		Path temporary = Files.createTempFile(parent, absolutePath.getFileName().toString(), ".tmp");
		try {
			Set<PosixFilePermission> permissions = null;
			if (Files.exists(absolutePath)) {
				try {
					permissions = Files.getPosixFilePermissions(absolutePath);
				} catch (UnsupportedOperationException ignored) {
					// The filesystem does not expose POSIX permissions.
				}
			}
			if (permissions != null) {
				Files.setPosixFilePermissions(temporary, permissions);
			}
			Files.writeString(temporary, contents, StandardCharsets.UTF_8);
			try {
				Files.move(temporary, absolutePath, StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temporary, absolutePath, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	private static final class Line {
		private final String text;
		private final String ending;

		private Line(String text, String ending) {
			this.text = text;
			this.ending = ending;
		}
	}
}
