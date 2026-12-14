DROP FUNCTION IF EXISTS ensure_grid_id;
DELIMITER //
CREATE FUNCTION ensure_grid_id(p_lon DOUBLE, p_lat DOUBLE)
RETURNS INT
DETERMINISTIC
MODIFIES SQL DATA
BEGIN
    DECLARE earth_radius_km DOUBLE DEFAULT 6371.00877;
    DECLARE grid_km DOUBLE DEFAULT 5.0;
    DECLARE slat1_deg DOUBLE DEFAULT 30.0;
    DECLARE slat2_deg DOUBLE DEFAULT 60.0;
    DECLARE olon_deg DOUBLE DEFAULT 126.0;
    DECLARE olat_deg DOUBLE DEFAULT 38.0;
    DECLARE xo_offset DOUBLE DEFAULT 210 / grid_km;
    DECLARE yo_offset DOUBLE DEFAULT 675 / grid_km;

    DECLARE pi_val DOUBLE DEFAULT ASIN(1.0) * 2.0;
    DECLARE deg_to_rad DOUBLE DEFAULT pi_val / 180.0;
    DECLARE re_grid DOUBLE;
    DECLARE sn_val DOUBLE;
    DECLARE sf_val DOUBLE;
    DECLARE ro_val DOUBLE;
    DECLARE ra_val DOUBLE;
    DECLARE theta DOUBLE;
    DECLARE xx DOUBLE;
    DECLARE yy DOUBLE;
    DECLARE gx INT;
    DECLARE gy INT;
    DECLARE gid INT;

    SET re_grid = earth_radius_km / grid_km;
    SET sn_val = LOG(COS(slat1_deg * deg_to_rad) / COS(slat2_deg * deg_to_rad))
        / LOG(TAN(pi_val * 0.25 + slat2_deg * deg_to_rad * 0.5)
        / TAN(pi_val * 0.25 + slat1_deg * deg_to_rad * 0.5));
    SET sf_val = TAN(pi_val * 0.25 + slat1_deg * deg_to_rad * 0.5);
    SET sf_val = POW(sf_val, sn_val) * COS(slat1_deg * deg_to_rad) / sn_val;
    SET ro_val = TAN(pi_val * 0.25 + olat_deg * deg_to_rad * 0.5);
    SET ro_val = re_grid * sf_val / POW(ro_val, sn_val);

    SET ra_val = TAN(pi_val * 0.25 + p_lat * deg_to_rad * 0.5);
    SET ra_val = re_grid * sf_val / POW(ra_val, sn_val);
    SET theta = p_lon * deg_to_rad - olon_deg * deg_to_rad;
    IF theta > pi_val THEN SET theta = theta - 2.0 * pi_val; END IF;
    IF theta < -pi_val THEN SET theta = theta + 2.0 * pi_val; END IF;
    SET theta = theta * sn_val;

    SET xx = ra_val * SIN(theta) + xo_offset;
    SET yy = ro_val - ra_val * COS(theta) + yo_offset;

    -- KMA grid number = FLOOR(value + 1.5). CAST(... AS SIGNED) rounds instead of truncating,
    -- so CAST(value + 0.5 AS SIGNED) lands on the neighbouring cell for half of all points.
    SET gx = FLOOR(xx + 1.5);
    SET gy = FLOOR(yy + 1.5);

    SELECT MIN(id) INTO gid
    FROM grid
    WHERE x = gx AND y = gy;

    IF gid IS NULL THEN
        INSERT INTO grid (x, y) VALUES (gx, gy);
        SET gid = LAST_INSERT_ID();
    END IF;

    RETURN gid;
END//
DELIMITER ;
