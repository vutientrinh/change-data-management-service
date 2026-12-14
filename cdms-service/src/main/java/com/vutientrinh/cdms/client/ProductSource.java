package com.vutientrinh.cdms.client;

public interface ProductSource {

  FetchedPage fetchPage(int pageIndex, int pageSize);
}
