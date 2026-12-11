package com.stt.portfolioupdater;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

public class NordnetQuoteFetcherTest {

	@Test
	public void onlyFinnishExchangeIsEligibleForAutomaticStockRegistration() {
		NordnetQuoteFetcher finnishFetcher = new NordnetQuoteFetcher(
				"https://www.nordnet.fi/osakkeet/kurssit?page=1&exchangeCountry=FI", "");
		NordnetQuoteFetcher swedishFetcher = new NordnetQuoteFetcher(
				"https://www.nordnet.fi/osakkeet/kurssit?page=1&exchangeCountry=SE", "");

		assertTrue(finnishFetcher.isFinnishExchange());
		assertFalse(swedishFetcher.isFinnishExchange());
	}

	@Test
	public void extractsStockSymbolsAndCurrenciesFromEmbeddedNordnetState() {
		String html = "{\"state\":\"{\\\"instrument_info\\\":{\\\"name\\\":\\\"Aä Oyj\\\","
				+ "\\\"long_name\\\":\\\"Aä Oyj\\\",\\\"symbol\\\":\\\"NDA FI\\\","
				+ "\\\"currency\\\":\\\"EUR\\\"}}\"}";

		Map<String, NordnetQuoteFetcher.NordnetInstrument> instruments =
				NordnetQuoteFetcher.extractInstruments(html);

		assertEquals("NDA FI", instruments.get("Aä Oyj").ticker());
		assertEquals("EUR", instruments.get("Aä Oyj").currency());
	}
}
