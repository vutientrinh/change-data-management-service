package com.vutientrinh.vietful.product;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
public class Product {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long productId;

  @Column(nullable = false, unique = true)
  private String sku;

  @Column(nullable = false, unique = true)
  private String partnerSku;

  @Column(nullable = false)
  private String productName;

  @Column(nullable = false)
  private String assetType;

  private boolean hasSerial;
  private boolean hasExpiration;
  private String color;
  private String size;
  private String description;
  private boolean isActive;

  @ElementCollection
  @CollectionTable(name = "product_units", joinColumns = @JoinColumn(name = "product_id"))
  @OrderBy("unitCode")
  private List<ProductUnit> units = new ArrayList<>();

  @ElementCollection
  @CollectionTable(name = "product_categories", joinColumns = @JoinColumn(name = "product_id"))
  @OrderBy("categoryCode")
  private List<ProductCategory> categories = new ArrayList<>();

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Column(nullable = false)
  private Instant updatedAt;

  protected Product() {
  }

  public Product(ProductData data, Instant now) {
    this.isActive = true;
    this.createdAt = now;
    apply(data, now);
  }

  public void apply(ProductData data, Instant now) {
    this.sku = data.sku();
    this.partnerSku = data.partnerSku();
    this.productName = data.productName();
    this.assetType = data.assetType();
    this.hasSerial = data.hasSerial();
    this.hasExpiration = data.hasExpiration();
    this.color = data.color();
    this.size = data.size();
    this.description = data.description();
    this.units.clear();
    this.units.addAll(data.units());
    this.categories.clear();
    this.categories.addAll(data.categories());
    this.updatedAt = now;
  }

  public void activate(Instant now) {
    this.isActive = true;
    this.updatedAt = now;
  }

  public void deactivate(Instant now) {
    this.isActive = false;
    this.updatedAt = now;
  }

  public void changeProductName(String productName, Instant now) {
    this.productName = productName;
    this.updatedAt = now;
  }

  public void changeColor(String color, Instant now) {
    this.color = color;
    this.updatedAt = now;
  }

  public void changeSize(String size, Instant now) {
    this.size = size;
    this.updatedAt = now;
  }

  public void changeDescription(String description, Instant now) {
    this.description = description;
    this.updatedAt = now;
  }

  public void changeSellingPrice(String unitCode, Double sellingPrice, Instant now) {
    units.replaceAll(u -> u.unitCode().equals(unitCode) ? u.withSellingPrice(sellingPrice) : u);
    this.updatedAt = now;
  }

  public void replaceCategories(List<ProductCategory> newCategories, Instant now) {
    categories.clear();
    categories.addAll(newCategories);
    this.updatedAt = now;
  }

  public Long getProductId() {
    return productId;
  }

  public String getSku() {
    return sku;
  }

  public String getPartnerSku() {
    return partnerSku;
  }

  public String getProductName() {
    return productName;
  }

  public String getAssetType() {
    return assetType;
  }

  public boolean hasSerial() {
    return hasSerial;
  }

  public boolean hasExpiration() {
    return hasExpiration;
  }

  public String getColor() {
    return color;
  }

  public String getSize() {
    return size;
  }

  public String getDescription() {
    return description;
  }

  public boolean isActive() {
    return isActive;
  }

  public List<ProductUnit> getUnits() {
    return List.copyOf(units);
  }

  public List<ProductCategory> getCategories() {
    return List.copyOf(categories);
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
