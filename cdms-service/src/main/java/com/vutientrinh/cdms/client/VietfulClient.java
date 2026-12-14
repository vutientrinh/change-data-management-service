package com.vutientrinh.cdms.client;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.vutientrinh.cdms.config.PullProperties;
import com.vutientrinh.cdms.config.VietfulProperties;
import com.vutientrinh.cdms.dto.ProductDto;
import com.vutientrinh.cdms.exception.VietfulUnavailableException;

@Component
public class VietfulClient implements ProductSource {

  private static final ParameterizedTypeReference<List<ProductDto>> PRODUCT_LIST = new ParameterizedTypeReference<>() {
  };

  private final RestClient restClient;
  private final RetryTemplate retryTemplate;
  private final Clock clock;

  public VietfulClient(RestClient.Builder builder, VietfulProperties vietful, PullProperties pull, Clock clock) {
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(vietful.connectionTimeout()).build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(vietful.readTimeout());
    this.restClient = builder.baseUrl(vietful.baseUrl()).requestFactory(requestFactory).build();
    this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
        .maxRetries(pull.maxRetries())
        .delay(pull.retryDelay())
        .multiplier(2)
        .includes(ResourceAccessException.class, HttpServerErrorException.class)
        .build());
    this.clock = clock;
  }

  @Override
  public FetchedPage fetchPage(int pageIndex, int pageSize) {
    try {
      return retryTemplate.execute(() -> fetchOnce(pageIndex, pageSize));
    } catch (RetryException e) {
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      throw new VietfulUnavailableException(
          "Fetching page " + pageIndex + " from Vietful failed: " + cause.getMessage(), cause);
    }
  }

  private FetchedPage fetchOnce(int pageIndex, int pageSize) {
    Instant observedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
    List<ProductDto> items = restClient.get()
        .uri(uri -> uri.path("/api/v1/Products")
            .queryParam("PageIndex", pageIndex)
            .queryParam("PageSize", pageSize)
            .build())
        .retrieve()
        .body(PRODUCT_LIST);
    return new FetchedPage(items, observedAt);
  }
}
