package com.vutientrinh.vietful.product;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.vutientrinh.vietful.product.dto.CreateProductResponse;
import com.vutientrinh.vietful.product.dto.ErrorResponse;
import com.vutientrinh.vietful.product.dto.ProductDetailResponse;
import com.vutientrinh.vietful.product.dto.ProductRequest;
import com.vutientrinh.vietful.product.dto.ProductResponse;
import com.vutientrinh.vietful.web.ApiException;
import com.vutientrinh.vietful.web.EmulatorProperties;

@Service
public class ProductService {
  private final ProductRepository repository;
  private final TransactionTemplate transactionTemplate;
  private final EmulatorProperties properties;
  private final Clock clock;

  public ProductService(ProductRepository repository, TransactionTemplate transactionTemplate,
      EmulatorProperties properties, Clock clock) {
    this.repository = repository;
    this.transactionTemplate = transactionTemplate;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<ProductResponse> list(String keyword, String skus, String partnerSkus, int pageIndex, int pageSize) {
    if (pageIndex < 0) {
      throw ApiException.badRequest("INVALID_PAGE_INDEX", "PageIndex must be >= 0");
    }
    if (pageSize < 1 || pageSize > properties.maxPageSize()) {
      throw ApiException.badRequest("INVALID_PAGE_SIZE",
          "PageSize must be between 1 and " + properties.maxPageSize());
    }
    Specification<Product> spec = Specification.unrestricted();
    if (keyword != null && !keyword.isBlank()) {
      spec = spec.and(ProductSpecifications.keyword(keyword.trim()));
    }
    List<String> skuList = splitCsv(skus);
    if (!skuList.isEmpty()) {
      spec = spec.and(ProductSpecifications.skuIn(skuList));
    }
    List<String> partnerSkuList = splitCsv(partnerSkus);
    if (!partnerSkuList.isEmpty()) {
      spec = spec.and(ProductSpecifications.partnerSkuIn(partnerSkuList));
    }
    var page = PageRequest.of(pageIndex, pageSize, Sort.by("productId"));
    return repository.findAll(spec, page).stream().map(ProductMapper::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public ProductDetailResponse getByPartnerSku(String partnerSku) {
    return repository.findByPartnerSku(partnerSku)
        .map(ProductMapper::toDetail)
        .orElseThrow(() -> ApiException.notFound("PRODUCT_NOT_FOUND", "No product with PartnerSKU " + partnerSku));
  }

  public List<CreateProductResponse> create(List<ProductRequest> requests) {
    if (requests == null || requests.isEmpty()) {
      throw ApiException.badRequest("EMPTY_REQUEST", "Request body must contain at least one product");
    }
    List<CreateProductResponse> results = new ArrayList<>(requests.size());
    for (ProductRequest request : requests) {
      results.add(createOne(request));
    }
    return results;
  }

  private CreateProductResponse createOne(ProductRequest request) {
    if (request == null) {
      return CreateProductResponse.failure(null, null,
          List.of(new ErrorResponse("Product must not be null", "INVALID_REQUEST")));
    }
    List<ErrorResponse> errors = ProductMapper.validate(request);
    if (!errors.isEmpty()) {
      return CreateProductResponse.failure(request.sku(), request.partnerSKU(), errors);
    }
    ProductData data = ProductMapper.toData(request);
    try {
      return transactionTemplate.execute(status -> {
        List<ErrorResponse> conflicts = new ArrayList<>();
        if (repository.existsBySku(data.sku())) {
          conflicts.add(new ErrorResponse("SKU already exists", "SKU_EXISTED"));
        }
        if (repository.existsByPartnerSku(data.partnerSku())) {
          conflicts.add(new ErrorResponse("PartnerSKU already exists", "PARTNER_SKU_EXISTED"));
        }
        if (!conflicts.isEmpty()) {
          return CreateProductResponse.failure(data.sku(), data.partnerSku(), conflicts);
        }
        Product saved = repository.saveAndFlush(new Product(data, now()));
        return CreateProductResponse.success(saved.getProductId(), saved.getSku(), saved.getPartnerSku());
      });
    } catch (DataIntegrityViolationException e) {
      return CreateProductResponse.failure(data.sku(), data.partnerSku(),
          List.of(new ErrorResponse("SKU or PartnerSKU already exists", "DUPLICATED")));
    }
  }

  @Transactional
  public void update(long productId, ProductRequest request) {
    if (request == null) {
      throw ApiException.badRequest("INVALID_REQUEST", "Request body is required");
    }
    Product product = findOrThrow(productId);
    List<ErrorResponse> errors = ProductMapper.validate(request);
    if (!errors.isEmpty()) {
      throw ApiException.badRequest(errors.get(0).code(), errors.get(0).message());
    }
    ProductData data = ProductMapper.toData(request);
    if (repository.existsBySkuAndProductIdNot(data.sku(), productId)) {
      throw ApiException.badRequest("SKU_EXISTED", "SKU already exists");
    }
    if (repository.existsByPartnerSkuAndProductIdNot(data.partnerSku(), productId)) {
      throw ApiException.badRequest("PARTNER_SKU_EXISTED", "PartnerSKU already exists");
    }
    product.apply(data, now());
  }

  @Transactional
  public void activate(long productId) {
    findOrThrow(productId).activate(now());
  }

  @Transactional
  public void deactivate(long productId) {
    findOrThrow(productId).deactivate(now());
  }

  private Product findOrThrow(long productId) {
    return repository.findById(productId)
        .orElseThrow(() -> ApiException.notFound("PRODUCT_NOT_FOUND", "No product with id " + productId));
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static List<String> splitCsv(String csv) {
    if (csv == null || csv.isBlank()) {
      return List.of();
    }
    return Arrays.stream(csv.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .distinct()
        .toList();
  }
}
