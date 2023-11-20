package cz.antik.newsletter.model;

import org.springframework.data.annotation.Id;

public class CurrencyRatesDAO {
    @Id
    private String id;
    private String currencyName;
    private Double value;

    public CurrencyRatesDAO(String id, String currencyName, Double value) {
        this.id = id;
        this.currencyName = currencyName;
        this.value = value;
    }

    public CurrencyRatesDAO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCurrencyName() {
        return currencyName;
    }

    public void setCurrencyName(String currencyName) {
        this.currencyName = currencyName;
    }

    public Double getValue() {
        return value;
    }

    public void setValue(Double value) {
        this.value = value;
    }
}
