package cctv_backend.demo.repository;

import cctv_backend.demo.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    /** All alerts that belong to cameras of the given user, newest first. */
    List<Alert> findByCameraUserIdOrderByTimestampDesc(Long userId);

    @Query("SELECT a FROM Alert a WHERE a.camera.id = :cameraId")
    List<Alert> findByCameraId(@Param("cameraId") Long cameraId);
}
