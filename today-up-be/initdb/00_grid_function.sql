DROP FUNCTION IF EXISTS ensure_grid_id;
DELIMITER //
CREATE FUNCTION ensure_grid_id(p_lon DOUBLE, p_lat DOUBLE)
RETURNS INT
DETERMINISTIC
MODIFIES SQL DATA
BEGIN
    DECLARE v_x INT;
    DECLARE v_y INT;
    DECLARE v_id INT;

    SET v_x = ROUND(p_lon * 100000);
    SET v_y = ROUND(p_lat * 100000);

    SELECT MIN(id) INTO v_id
    FROM grid
    WHERE x = v_x AND y = v_y;

    IF v_id IS NULL THEN
        INSERT INTO grid (x, y) VALUES (v_x, v_y);
        SET v_id = LAST_INSERT_ID();
    END IF;

    RETURN v_id;
END//
DELIMITER ;
