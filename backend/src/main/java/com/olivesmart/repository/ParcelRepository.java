package com.olivesmart.repository;

import com.olivesmart.entity.Parcel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {

    /**
     * Calcule la surface réelle en hectares avec PostGIS (projection geography en m²).
     */
    @Query(value = "SELECT COALESCE(ST_Area(ST_SetSRID(ST_GeomFromText(:wkt), 4326)::geography) / 10000.0, 0.0)", nativeQuery = true)
    Double calculateAreaHectares(@Param("wkt") String wktPolygon);
}
