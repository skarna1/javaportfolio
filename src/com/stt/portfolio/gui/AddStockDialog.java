package com.stt.portfolio.gui;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;

import com.stt.portfolio.I_TickerManager;

public class AddStockDialog extends BaseDialog {

    private JTextField tickerField;
    private JTextField nameField;
    private JComboBox<String> sectorList;
    private JComboBox<String> typeList;
    private JComboBox<String> currencyList;
    private JTextField priceDividerField;
    private JTextField countryField;

    public AddStockDialog(Component frameComp, Component locationComp, String title, 
                         I_TickerManager tickerManager, String[] sectors) {
        this(frameComp, locationComp, title, tickerManager, sectors, "", "", "EUR", "Suomi", null);
    }

    public AddStockDialog(Component frameComp, Component locationComp, String title,
                         I_TickerManager tickerManager, String[] sectors, String ticker,
                         String name, String currency, String country) {
        this(frameComp, locationComp, title, tickerManager, sectors, ticker, name, currency,
                country, "Muut");
    }

    private AddStockDialog(Component frameComp, Component locationComp, String title,
                           I_TickerManager tickerManager, String[] sectors, String ticker,
                           String name, String currency, String country, String initialSector) {
        super(frameComp, locationComp, title, tickerManager);

        tickerField = new JTextField(FIELD_LEN);
        nameField = new JTextField(FIELD_LEN);
        sectorList = new JComboBox<>(sectorsWithOtherOption(sectors));
        priceDividerField = new JTextField(FIELD_LEN);
        countryField = new JTextField(FIELD_LEN);
        tickerField.setText(ticker);
        nameField.setText(name);
        countryField.setText(country);

        // Type combo box: Stock (S) or Option (O)
        typeList = new JComboBox<>(new String[]{"Osake (S)", "Optio (O)"});

        // Currency combo box - get from tickerManager
        Object[] ccys = tickerManager.getCcys();
        Set<String> currencies = new LinkedHashSet<>();
        currencies.add("EUR");
        for (Object ccy : ccys) {
            currencies.add((String) ccy);
        }
        currencies.add(currency);
        currencyList = new JComboBox<>(currencies.toArray(new String[0]));
        currencyList.setSelectedItem(currency);

        // Price divider default
        priceDividerField.setText("1");
        if (initialSector != null) {
            sectorList.setSelectedItem(initialSector);
        }

        JLabel[] labels = new JLabel[]{
                new JLabel("Ticker: "),
                new JLabel("Nimi: "),
                new JLabel("Toimiala: "),
                new JLabel("Tyyppi: "),
                new JLabel("Valuutta: "),
                new JLabel("Hintajakaja: "),
                new JLabel("Maa: ")
        };

        Component[] components = new Component[]{
                tickerField,
                nameField,
                sectorList,
                typeList,
                currencyList,
                priceDividerField,
                countryField
        };

	okButton.setEnabled(true);

        init(labels, components);
    }

    private static String[] sectorsWithOtherOption(String[] sectors) {
        Set<String> options = new LinkedHashSet<>();
        if (sectors != null) {
            for (String sector : sectors) {
                options.add(sector);
            }
        }
        options.add("Muut");
        return options.toArray(new String[0]);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (BUTTON_OK.equals(e.getActionCommand())) {
            if (validateInput()) {
                super.actionPerformed(e);
            }
        } else {
            super.actionPerformed(e);
        }
    }

    private boolean validateInput() {
        String ticker = tickerField.getText().trim();
        String name = nameField.getText().trim();
        Object selectedSector = sectorList.getSelectedItem();
        String sector = selectedSector == null ? "" : selectedSector.toString().trim();

        if (ticker.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ticker on pakollinen", "Virhe", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nimi on pakollinen", "Virhe", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (sector.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Toimiala on pakollinen", "Virhe", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        try {
            Integer.parseInt(priceDividerField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Hintajakaja pitää olla numero", "Virhe", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        return true;
    }

    public String getTicker() {
        return tickerField.getText().trim();
    }

    public String getStockName() {
        return nameField.getText().trim();
    }

    public String getSector() {
        Object selected = sectorList.getSelectedItem();
        return selected == null ? "" : selected.toString().trim();
    }

    public String getStockType() {
        String selected = (String) typeList.getSelectedItem();
        return selected.contains("Optio") ? "O" : "S";
    }

    public String getCurrency() {
        return (String) currencyList.getSelectedItem();
    }

    public int getPriceDivider() {
        return Integer.parseInt(priceDividerField.getText().trim());
    }

    public String getCountry() {
        return countryField.getText().trim();
    }
}
