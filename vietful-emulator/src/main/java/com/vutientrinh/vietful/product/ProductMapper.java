package com.vutientrinh.vietful.product;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.vutientrinh.vietful.product.dto.CategoryItem;
import com.vutientrinh.vietful.product.dto.ErrorResponse;
import com.vutientrinh.vietful.product.dto.ProductDetailResponse;
import com.vutientrinh.vietful.product.dto.ProductRequest;
import com.vutientrinh.vietful.product.dto.ProductResponse;
import com.vutientrinh.vietful.product.dto.ProductUnitItem;
import com.vutientrinh.vietful.product.dto.UnitItem;

final class ProductMapper {
  static final String ASSET_TYPE_SINGLE = "Single";
  private static final int SERIAL = 1;
  private static final int NON_SERIAL = 2;

  private ProductMapper() {
  }

  static ProductResponse toResponse(Product p) {
    return new ProductResponse(p.getProductId(), p.getSku(), p.getPartnerSku(), p.getProductName(),
        p.getAssetType(), p.hasSerial(), p.hasExpiration(), p.getColor(), p.getSize(), p.getDescription(),
        p.isActive(),
        p.getUnits().stream().map(ProductUnit::unitCode).toList(),
        p.getCategories().stream().map(c -> new CategoryItem(c.categoryCode(), c.categoryName())).toList());
  }

  static ProductDetailResponse toDetail(Product p) {
    return new ProductDetailResponse(p.getProductId(), p.getProductName(), p.getSku(), p.getPartnerSku(),
        p.getAssetType(), p.hasSerial(), p.hasExpiration(), p.getColor(), p.getSize(), p.getDescription(),
        p.isActive(),
        p.getUnits().stream().map(u -> new UnitItem(u.unitCode(), u.unitName(), u.length(), u.width(),
            u.height(), u.weight(), u.costPrice(), u.sellingPrice())).toList(),
        p.getCategories().stream().map(c -> new CategoryItem(c.categoryCode(), c.categoryName())).toList());
  }

  static List<ErrorResponse> validate(ProductRequest r) {
    List<ErrorResponse> errors = new ArrayList<>();
    if (isBlank(r.sku())) {
      errors.add(new ErrorResponse("SKU is required", "SKU_REQUIRED"));
    } else if (r.sku().trim().length() > 64) {
      errors.add(new ErrorResponse("SKU must be at most 64 characters", "SKU_TOO_LONG"));
    }
    if (r.partnerSKU() != null && r.partnerSKU().trim().length() > 64) {
      errors.add(new ErrorResponse("PartnerSKU must be at most 64 characters", "PARTNER_SKU_TOO_LONG"));
    }
    if (isBlank(r.productName())) {
      errors.add(new ErrorResponse("ProductName is required", "PRODUCT_NAME_REQUIRED"));
    }
    if (r.assetType() != null && !ASSET_TYPE_SINGLE.equalsIgnoreCase(r.assetType())) {
      errors.add(new ErrorResponse("Only AssetType Single is supported by the emulator", "ASSET_TYPE_NOT_SUPPORTED"));
    }
    if (r.serialType() != null && r.serialType() != SERIAL && r.serialType() != NON_SERIAL) {
      errors.add(new ErrorResponse("SerialType must be 1 (Serial) or 2 (NonSerial)", "INVALID_SERIAL_TYPE"));
    }
    validateUnits(r, errors);
    validateCategories(r, errors);
    return errors;
  }

  private static void validateUnits(ProductRequest r, List<ErrorResponse> errors) {
    boolean noUnitList = r.productUnits() == null || r.productUnits().isEmpty();
    if (noUnitList && isBlank(r.unitCode())) {
      errors.add(new ErrorResponse("UnitCode or ProductUnits is required", "UNIT_REQUIRED"));
      return;
    }
    if (noUnitList) {
      return;
    }
    Set<String> codes = new HashSet<>();
    for (ProductUnitItem unit : r.productUnits()) {
      if (isBlank(unit.unitCode())) {
        errors.add(new ErrorResponse("Every product unit needs a UnitCode", "UNIT_CODE_REQUIRED"));
      } else if (!codes.add(unit.unitCode().trim())) {
        errors.add(new ErrorResponse("Duplicated unit code " + unit.unitCode(), "DUPLICATED_UNIT_CODE"));
      }
    }
  }

  private static void validateCategories(ProductRequest r, List<ErrorResponse> errors) {
    if (r.categories() == null) {
      return;
    }
    Set<String> codes = new HashSet<>();
    for (CategoryItem c : r.categories()) {
      if (isBlank(c.categoryCode())) {
        errors.add(new ErrorResponse("Every category needs a CategoryCode", "CATEGORY_CODE_REQUIRED"));
      } else if (!codes.add(c.categoryCode().trim())) {
        errors.add(new ErrorResponse("Duplicated category " + c.categoryCode(), "DUPLICATED_CATEGORY_CODE"));
      }
    }
  }

  static ProductData toData(ProductRequest r) {
    String sku = r.sku().trim();
    String partnerSku = isBlank(r.partnerSKU()) ? sku : r.partnerSKU().trim();
    List<ProductCategory> categories = r.categories() == null ? List.of()
        : r.categories().stream()
            .map(c -> new ProductCategory(c.categoryCode().trim(), c.categoryName()))
            .toList();
    return new ProductData(sku, partnerSku, r.productName().trim(), ASSET_TYPE_SINGLE,
        r.serialType() != null && r.serialType() == SERIAL,
        Boolean.TRUE.equals(r.isExpiryDate()),
        r.color(), r.size(), r.description(), toUnits(r), categories);
  }

  private static List<ProductUnit> toUnits(ProductRequest r) {
    if (r.productUnits() == null || r.productUnits().isEmpty()) {
      return List.of(new ProductUnit(r.unitCode().trim(), r.unitName(), 1, true,
          null, null, null, null, null, null));
    }
    boolean anyBase = r.productUnits().stream().anyMatch(u -> Boolean.TRUE.equals(u.isBaseUnit()));
    String baseCode = !isBlank(r.unitCode()) ? r.unitCode().trim() : r.productUnits().get(0).unitCode().trim();
    return r.productUnits().stream()
        .map(u -> {
          String code = u.unitCode().trim();
          boolean base = anyBase ? Boolean.TRUE.equals(u.isBaseUnit()) : code.equals(baseCode);
          int qty = u.baseUnitQty() == null || u.baseUnitQty() < 1 ? 1 : u.baseUnitQty();
          return new ProductUnit(code, u.unitName(), qty, base, u.weight(), u.length(), u.width(),
              u.height(), u.costPrice(), u.sellingPrice());
        })
        .toList();
  }

  private static boolean isBlank(String s) {
    return s == null || s.isBlank();
  }
}
