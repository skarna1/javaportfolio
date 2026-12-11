package com.stt.portfolioupdater;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.lang.reflect.InvocationTargetException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.atomic.AtomicReference;

import javax.xml.xpath.XPathExpressionException;
import javax.swing.SwingUtilities;

import com.google.gson.JsonParser;
import com.stt.portfolio.Stock;
import com.stt.portfolio.TickerManager;
import com.stt.portfolio.gui.AddStockDialog;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

public class NordnetQuoteFetcher extends HTTPQuoteFetcher {

	protected Map<String, String> tickers;
	protected Map<String, Boolean> found = new HashMap<>();
	protected String SYMBOL_MAP_FILE_FI = "etc/NordnetStockQuoteFetcher.txt";
	protected String SYMBOL_MAP_FILE_SE = "etc/NordnetStockQuoteFetcher_se.txt";
	protected Boolean reportUnknownName = true;
	protected int pages = 2;
	protected String ccy = "EUR";
	private static final Pattern INSTRUMENT_PATTERN = Pattern.compile(
			"\"instrument_info\"\\s*:\\s*\\{[^}]*?\"name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""
			+ "[^}]*?\"symbol\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\""
			+ "[^}]*?\"currency\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"",
			Pattern.DOTALL);

	static record NordnetInstrument(String ticker, String currency) {
	}

	private static record ReviewedStock(String ticker, String name, String sector, String type,
			int priceDivider, String currency, String country) {
	}

	public NordnetQuoteFetcher() {
		tickers = new HashMap<>();
	}

	public NordnetQuoteFetcher(String uri, String xpath) {
		this.uri = uri;
		this.xpath = xpath;
		tickers = new HashMap<>();
	}

	private void readTickersForExchange(String exchange) {
		if ("OMXS".equals(exchange)) {
			this.ccy = "SEK";
			this.reportUnknownName = false;
			this.pages=11;
		    readTickers(this.SYMBOL_MAP_FILE_SE);
		}
		else {
			readTickers(this.SYMBOL_MAP_FILE_FI);
		}
	}

	public void init() {
		String exchange = getExchange();
		readTickersForExchange(exchange);
	}

	private String getExchange()  {
		URI uri;
		try {
			uri = new URI(getUri());
			String query = uri.getQuery();
			if (query == null) {
				return "";
			}
			String[] parameters = query.split("&");
			for (String parameter : parameters) {
				if (parameter.equals("exchangeCountry=SE")) {
					return "OMXS";
				}
				if (parameter.equals("exchangeCountry=FI")) {
					return "OMXH";
				}
			}
		} catch (URISyntaxException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

		return "";
	}

	@Override
	public List<Item> parseHtml() {
		// System.out.println(getXpath());

		List<Item> items = new ArrayList<>();

		for (int page = 1; page <= this.pages; page++) {
			String uri = getUri();
			uri = uri.replaceAll("page=\\d{1,2}&", "page="+page+"&");
			try {
				Document document = fetchDocument(uri);
				if (document != null) {
					Map<String, NordnetInstrument> instruments = extractInstruments(document.html());
					Elements elements = document.selectXpath(getXpath());
					//System.out.println("Nodes : " + elements.size());

					for (int i = 0; i < elements.size(); i += 11) {

						Item item = new Item();

						String name = this.getValue(elements.get(i));
						//System.out.println("name: " + name);
						item.setName(name);
						item.setTicker(getTicker(name, instruments.get(name)));


						try {
							double v = Double.parseDouble(this.getNumberValue(elements.get(i + 2)));
							item.setLast(v);
						} catch (NumberFormatException e) {
						}
						try {
							double v = Double.parseDouble(this.getNumberValue(elements.get(i + 7)));
							item.setHigh(v);
						} catch (NumberFormatException e) {
						}
						try {
							double v = Double.parseDouble(this.getNumberValue(elements.get(i + 8)));
							item.setLow(v);
						} catch (NumberFormatException e) {
						}

						item.setGivenDate(new Date());
						// item.print();

						if (item.getTicker() != null) {
							double rate = 1.0;
							if (!ccy.equals("EUR")) {
								rate = CcyFactory.createCcyFetcher().getExchangeRate(ccy);
							}
							item.setRate(rate);
							items.add(item);
							// item.print();
						}
					}
				}
			} catch (XPathExpressionException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (Exception e1) {
				// TODO Auto-generated catch block
				e1.printStackTrace();
			}
		}

		Set<String> notFoundNames = found
				.entrySet()
				.stream()
				.filter(entry -> Objects.equals(entry.getValue(), false))
				.map(Map.Entry::getKey)
				.collect(Collectors.toSet());

		if (notFoundNames.size() > 0) {
			System.out.println("Could not found ticker for:");
			notFoundNames.forEach(System.out::println);
		}
		return items;
	}

	private String getTicker(String name, NordnetInstrument instrument) {
		String ticker = tickers.get(name);
		boolean missingFromNordnetMap = ticker == null;
		if (!missingFromNordnetMap) {
			found.put(name, true);
		} else {
			if (instrument == null || instrument.ticker().isBlank()) {
				return getTicker(name);
			}
			ticker = instrument.ticker();
		}

		if (!isFinnishExchange()) {
			return missingFromNordnetMap ? getTicker(name) : ticker;
		}

		String currency = instrument == null || instrument.currency().isBlank()
				? ccy : instrument.currency();
		String country = "Suomi";
		Path symbolMap = Path.of(SYMBOL_MAP_FILE_FI);
		try {
			TickerManager tickerManager = TickerManager.createTickerManager();
			boolean missingFromTickerFile = tickerManager.getStock(ticker) == null;
			ReviewedStock reviewedStock = null;
			if (missingFromTickerFile) {
				reviewedStock = reviewNordnetStock(tickerManager, ticker, name, currency, country);
				if (reviewedStock == null) {
					return null;
				}
				ticker = reviewedStock.ticker();
				currency = reviewedStock.currency();
				country = reviewedStock.country();
			}

			Stock stock = tickerManager.getStock(ticker);
			String stockName = reviewedStock == null && stock != null ? stock.getName() : name;
			String sector = reviewedStock == null ? "Muut" : reviewedStock.sector();
			String type = reviewedStock == null ? "S" : reviewedStock.type();
			int priceDivider = reviewedStock == null ? 1 : reviewedStock.priceDivider();
			if (missingFromNordnetMap || reviewedStock != null) {
				tickerManager.registerNordnetStock(ticker, stockName, name, sector, type,
						priceDivider, currency, country, symbolMap);
				tickers.put(name, ticker);
			}
			found.put(name, true);
			if (missingFromNordnetMap || missingFromTickerFile) {
				System.out.println("Added Nordnet stock: " + ticker + " " + name);
			}
			return ticker;
		} catch (IOException | IllegalStateException e) {
			System.err.println("Could not register Nordnet stock " + name + " (" + ticker + ")");
			e.printStackTrace();
			return null;
		}
	}

	boolean isFinnishExchange() {
		return "OMXH".equals(getExchange());
	}

	private ReviewedStock reviewNordnetStock(TickerManager tickerManager, String ticker, String name,
			String currency, String country) {
		AtomicReference<ReviewedStock> reviewedStock = new AtomicReference<>();
		Runnable showDialog = () -> {
			AddStockDialog dialog = new AddStockDialog(null, null, "Tarkista uusi Nordnet-osake",
					tickerManager, tickerManager.getSectors(), ticker, name, currency, country);
			if (dialog.isOk()) {
				reviewedStock.set(new ReviewedStock(dialog.getTicker(), dialog.getStockName(),
						dialog.getSector(), dialog.getStockType(), dialog.getPriceDivider(),
						dialog.getCurrency(), dialog.getCountry()));
			}
		};

		try {
			if (SwingUtilities.isEventDispatchThread()) {
				showDialog.run();
			} else {
				SwingUtilities.invokeAndWait(showDialog);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while reviewing Nordnet stock " + name, e);
		} catch (InvocationTargetException e) {
			throw new IllegalStateException("Could not show Nordnet stock review dialog", e.getCause());
		}
		return reviewedStock.get();
	}

	static Map<String, NordnetInstrument> extractInstruments(String html) {
		Map<String, NordnetInstrument> instruments = new HashMap<>();
		String state = html.replace("\\\"", "\"");
		Matcher matcher = INSTRUMENT_PATTERN.matcher(state);
		while (matcher.find()) {
			String name = decodeJsonString(matcher.group(1));
			String ticker = decodeJsonString(matcher.group(2));
			String currency = decodeJsonString(matcher.group(3));
			instruments.put(name, new NordnetInstrument(ticker, currency));
		}
		return instruments;
	}

	private static String decodeJsonString(String value) {
		return JsonParser.parseString("\"" + value + "\"").getAsString();
	}

	private String getValue(Element element) {
		if (element == null)
			return "";
		String value = element.text().trim();
		return value;
	}

	private String getNumberValue(Element element) {
		String value = getValue(element).replace(',', '.');
		value = value.replaceAll(" ", "");
		value = value.replaceAll("[^\\d.]", "");
		return value;
	}

	protected String getTicker(String name) {
		// System.out.println(name);
		if (this.tickers.containsKey(name)) {
			found.put(name, true);
			return this.tickers.get(name);
		} else {
			if (reportUnknownName)
				System.out.println("ERROR: No ticker for " + name);
		}
		return null;
	}

	public void readTickers(String filename) {

		BufferedReader br = null;
		try {
			br = new BufferedReader(new FileReader(filename));
			String line = br.readLine();
			while (line != null) {
				line = line.trim();
				String[] items = line.split("[ \t]", 2);

				if (items.length > 1) {
					if (items[0].length() > 0) {
						String ticker = items[0].trim();
						ticker = ticker.replace('_', ' ');
						String name = items[1].trim();
						tickers.put(name, ticker);
						found.put(name, false);
					}
				}
				line = br.readLine();
			}
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		} catch (IOException e) {
		}

		finally {
			if (br != null) {
				try {
					br.close();
				} catch (IOException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}
			}
		}
	}

	public static void main(String[] args) {
		String uri = "https://www.nordnet.fi/osakkeet/kurssit?page=1&exchangeCountry=SE&limit=100&selectedTab=prices";
		String xpathstr = "(//div[@role=\"cell\"]/div/span/span | //div[2]/span/span/a)";

	

		
		NordnetQuoteFetcher fetcher = new NordnetQuoteFetcher(uri, xpathstr);
		List<Item> items = fetcher.parseHtml();
		for (Item item : items) {
			item.print();
		}
	}
}
