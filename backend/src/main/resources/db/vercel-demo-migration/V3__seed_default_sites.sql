INSERT INTO industrial_sites (site_id, name, location, created_at)
SELECT 'plant-a', 'Plant A — Main Manufacturing Floor', 'Building 1, North Wing', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM industrial_sites
    WHERE site_id = 'plant-a' OR name = 'Plant A — Main Manufacturing Floor'
);

INSERT INTO industrial_sites (site_id, name, location, created_at)
SELECT 'plant-b', 'Plant B — Assembly & Packaging', 'Building 2, South Wing', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM industrial_sites
    WHERE site_id = 'plant-b' OR name = 'Plant B — Assembly & Packaging'
);
