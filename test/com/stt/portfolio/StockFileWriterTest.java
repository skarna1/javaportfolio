package com.stt.portfolio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class StockFileWriterTest {

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@Test
	public void insertsNordnetStockByTickerAndPreservesLineEndings() {
		String existing = "AALLON Aallon Group\r\nBETA Beta Oyj\r\n";

		String updated = StockFileWriter.insertNordnetRecord(existing, "ALISA Alisa Pankki", "ALISA");

		assertEquals("AALLON Aallon Group\r\nALISA Alisa Pankki\r\nBETA Beta Oyj\r\n", updated);
	}

	@Test
	public void replacesTickerForExistingNordnetName() {
		String existing = "OLD_TICKER Nordnet Bank\r\nOTHER Other Bank\r\n";

		String updated = StockFileWriter.upsertNordnetRecord(existing,
				"NEW_TICKER Nordnet Bank", "NEW_TICKER", "Nordnet Bank");

		assertEquals("NEW_TICKER Nordnet Bank\r\nOTHER Other Bank\r\n", updated);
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

	@Test
	public void registersNordnetStockInPortfolioAndLookupFiles() throws Exception {
		Path directory = temporaryFolder.newFolder().toPath();
		Path csvFile = directory.resolve("tunnukset.csv");
		Path symbolMapFile = directory.resolve("NordnetStockQuoteFetcher.txt");
		TickerManager tickerManager = new TickerManager(csvFile.toString());

		tickerManager.registerNordnetStock("NDA FI", "Nordnet Bank", "Nordnet Bank",
				"rahoitus", "S", 1, "EUR", "Suomi", symbolMapFile);
		tickerManager.registerNordnetStock("NDA FI", "Nordnet Bank", "Nordnet Bank",
				"rahoitus", "S", 1, "EUR", "Suomi", symbolMapFile);

		assertNotNull(tickerManager.getStock("NDA FI"));
		assertEquals("rahoitus ; S ; NDA FI ; Nordnet Bank ; 1 ; EUR ; Suomi"
				+ System.lineSeparator(), Files.readString(csvFile, StandardCharsets.UTF_8));
		assertEquals("NDA_FI Nordnet Bank" + System.lineSeparator(),
				Files.readString(symbolMapFile, StandardCharsets.UTF_8));
	}
}
