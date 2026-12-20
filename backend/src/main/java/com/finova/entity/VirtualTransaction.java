package com.finova.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "virtual_transactions", indexes = {
    @Index(name = "idx_vt_portfolio_created", columnList = "portfolio_id, created_at")
})
public class VirtualTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portfolio_id", nullable = false)
    private VirtualPortfolio portfolio;

    @Column(nullable = false, length = 30)
    private String symbol;

    @Column(name = "asset_name", nullable = false, length = 150)
    private String assetName;

    @Column(name = "order_type", nullable = false, length = 10)
    private String orderType;

    @Column(name = "order_kind", length = 20)
    private String orderKind = "MARKET";

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "total_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalValue;

    @Column(name = "realized_pnl", precision = 12, scale = 2)
    private BigDecimal realizedPnl = BigDecimal.ZERO;

    @Column(name = "data_source", nullable = false, length = 80)
    private String dataSource = "SAMPLE_MARKET_DATASET";

    @Column(name = "quote_timestamp")
    private Instant quoteTimestamp;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public VirtualPortfolio getPortfolio() { return portfolio; }
    public void setPortfolio(VirtualPortfolio portfolio) { this.portfolio = portfolio; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public String getOrderKind() { return orderKind; }
    public void setOrderKind(String orderKind) { this.orderKind = orderKind; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getTotalValue() { return totalValue; }
    public void setTotalValue(BigDecimal totalValue) { this.totalValue = totalValue; }
    public BigDecimal getRealizedPnl() { return realizedPnl; }
    public void setRealizedPnl(BigDecimal realizedPnl) { this.realizedPnl = realizedPnl; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getQuoteTimestamp() { return quoteTimestamp; }
    public void setQuoteTimestamp(Instant quoteTimestamp) { this.quoteTimestamp = quoteTimestamp; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
