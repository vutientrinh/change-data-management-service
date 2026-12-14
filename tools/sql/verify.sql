SET search_path TO cdms;

SELECT 'consecutive_duplicate_content' AS violation, product_id, version
FROM (SELECT product_id, version, content_hash,
             lag(content_hash) OVER (PARTITION BY product_id ORDER BY version) AS prev_hash
      FROM product_changes) t
WHERE content_hash = prev_hash;

SELECT 'version_gap' AS violation, product_id, version
FROM (SELECT product_id, version,
             row_number() OVER (PARTITION BY product_id ORDER BY version) AS expected
      FROM product_changes) t
WHERE version <> expected;

SELECT 'observed_at_goes_backwards' AS violation, product_id, version
FROM (SELECT product_id, version, observed_at,
             lag(observed_at) OVER (PARTITION BY product_id ORDER BY version) AS prev_observed
      FROM product_changes) t
WHERE observed_at < prev_observed;

SELECT 'current_differs_from_last_change' AS violation, c.product_id, c.version
FROM product_current c
LEFT JOIN product_changes ch ON ch.product_id = c.product_id AND ch.version = c.version
WHERE ch.id IS NULL OR ch.content_hash <> c.content_hash;

SELECT 'summary' AS info,
       (SELECT count(*) FROM product_current) AS products,
       (SELECT count(*) FROM product_changes) AS changes,
       (SELECT count(*) FROM product_changes WHERE change_type = 'CREATED') AS created,
       (SELECT count(*) FROM product_changes WHERE change_type = 'UPDATED') AS updated;
