package com.finova.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "virtual_orders", indexes = {
    @Index(name = "idx_vo_port_status", columnList = "portfolio_id, status, created_at")
})
public class VirtualOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portfolio_id", nullable = false)
    private VirtualPortfolio portfolio;

    @Column(nullable = false, length = 40)
    private String symbol;

    @Column(nullable = false, length = 30)
    private String exchange = "NSE";

    @Column(name = "asset_name", nullable = false, length = 150)
    private String assetName;

    @Column(nullable = false, length = 10)
    private String side;

    @Column(name = "order_kind", nullable = false, length = 20)
    private String orderKind = "MARKET";

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "limit_price", precision = 12, scale = 2)
    private BigDecimal limitPrice;

    @Column(name = "stop_loss_price", precision = 12, scale = 2)
    private BigDecimal stopLossPrice;

    @Column(name = "target_price", precision = 12, scale = 2)
    private BigDecimal targetPrice;

    @Column(name = "executed_price", precision = 12, scale = 2)
    private BigDecimal executedPrice;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "execution_note", length = 500)
    private String executionNote;

    @Column(name = "quote_source", length = 120)
    private String quoteSource;

    @Column(name = "quote_timestamp")
    private Instant quoteTimestamp;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public VirtualPortfolio getPortfolio() { return portfolio; }
    public void setPortfolio(VirtualPortfolio portfolio) { this.portfolio = portfolio; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getExchange() { return exchange; }
    public void setExchange(String exchange) { this.exchange = exchange; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }
    public String getOrderKind() { return orderKind; }
    public void setOrderKind(String orderKind) { this.orderKind = orderKind; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getLimitPrice() { return limitPrice; }
    public void setLimitPrice(BigDecimal limitPrice) { this.limitPrice = limitPrice; }
    public BigDecimal getStopLossPrice() { return stopLossPrice; }
    public void setStopLossPrice(BigDecimal stopLossPrice) { this.stopLossPrice = stopLossPrice; }
    public BigDecimal getTargetPrice() { return targetPrice; }
    public void setTargetPrice(BigDecimal targetPrice) { this.targetPrice = targetPrice; }
    public BigDecimal getExecutedPrice() { return executedPrice; }
    public void setExecutedPrice(BigDecimal executedPrice) { this.executedPrice = executedPrice; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getExecutionNote() { return executionNote; }
    public void setExecutionNote(String executionNote) { this.executionNote = executionNote; }
    public String getQuoteSource() { return quoteSource; }
    public void setQuoteSource(String quoteSource) { this.quoteSource = quoteSource; }
    public Instant getQuoteTimestamp() { return quoteTimestamp; }
    public void setQuoteTimestamp(Instant quoteTimestamp) { this.quoteTimestamp = quoteTimestamp; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
