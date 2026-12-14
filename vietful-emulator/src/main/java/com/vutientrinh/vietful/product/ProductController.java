package com.vutientrinh.vietful.product;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vutientrinh.vietful.product.dto.CreateProductResponse;
import com.vutientrinh.vietful.product.dto.ProductDetailResponse;
import com.vutientrinh.vietful.product.dto.ProductRequest;
import com.vutientrinh.vietful.product.dto.ProductResponse;

@RestController
@RequestMapping({ "/api/v1/Products", "/api/v1/products" })
public class ProductController {
  private final ProductService productService;

  public ProductController(ProductService productService) {
    this.productService = productService;
  }

  @GetMapping
  List<ProductResponse> getProducts(
      @RequestParam(name = "Keyword", required = false) String keyword,
      @RequestParam(name = "SKUs", required = false) String skus,
      @RequestParam(name = "PartnerSKUs", required = false) String partnerSkus,
      @RequestParam(name = "PageIndex", defaultValue = "0") int pageIndex,
      @RequestParam(name = "PageSize", defaultValue = "10") int pageSize) {
    return productService.list(keyword, skus, partnerSkus, pageIndex, pageSize);
  }

  @GetMapping("/{partnerSKU}")
  ProductDetailResponse getProduct(@PathVariable("partnerSKU") String partnerSku) {
    return productService.getByPartnerSku(partnerSku);
  }

  @PostMapping
  List<CreateProductResponse> createProducts(@RequestBody List<ProductRequest> requests) {
    return productService.create(requests);
  }

  @PutMapping("/{id}")
  ResponseEntity<Void> updateProduct(@PathVariable("id") long id, @RequestBody ProductRequest request) {
    productService.update(id, request);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/{id}/activate")
  ResponseEntity<Void> activate(@PathVariable("id") long id) {
    productService.activate(id);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/{id}/de-activate")
  ResponseEntity<Void> deactivate(@PathVariable("id") long id) {
    productService.deactivate(id);
    return ResponseEntity.noContent().build();
  }
}
