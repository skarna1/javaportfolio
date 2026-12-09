package com.stt.portfolio;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StockFileWriterTest {

	@Test
	public void insertsNordnetStockByTickerAndPreservesLineEndings() {
		String existing = "AALLON Aallon Group\r\nBETA Beta Oyj\r\n";

		String updated = StockFileWriter.insertNordnetRecord(existing, "ALISA Alisa Pankki", "ALISA");

		assertEquals("AALLON Aallon Group\r\nALISA Alisa Pankki\r\nBETA Beta Oyj\r\n", updated);
	}

	@Test
	public void insertsCsvStockInMatchingSectorByTicker() {
		String existing = "# sectors\r\n"
				+ "teknologia ; S ; BITTI ; Bittium ; 1 ; EUR\r\n"
				+ "teknologia ; S ; DIGIA ; Digia ; 1 ; EUR\r\n"
				+ "energia ; S ; NESTE ; Neste ; 1 ; EUR\r\n";

		String updated = StockFileWriter.insertCsvRecord(existing,
				"teknologia ; S ; CYBER ; Cyber ; 1 ; EUR ; Finland", "teknologia", "CYBER");

		assertEquals("# sectors\r\n"
				+ "teknologia ; S ; BITTI ; Bittium ; 1 ; EUR\r\n"
				+ "teknologia ; S ; CYBER ; Cyber ; 1 ; EUR ; Finland\r\n"
				+ "teknologia ; S ; DIGIA ; Digia ; 1 ; EUR\r\n"
				+ "energia ; S ; NESTE ; Neste ; 1 ; EUR\r\n", updated);
	}

	@Test
	public void appendsCsvStockWhenSectorDoesNotExistAndFileHasNoFinalNewline() {
		String existing = "energia ; S ; NESTE ; Neste ; 1 ; EUR";

		String updated = StockFileWriter.insertCsvRecord(existing,
				"teknologia ; S ; DIGIA ; Digia ; 1 ; EUR", "teknologia", "DIGIA");

		assertEquals(existing + System.lineSeparator()
				+ "teknologia ; S ; DIGIA ; Digia ; 1 ; EUR" + System.lineSeparator(), updated);
	}
}
