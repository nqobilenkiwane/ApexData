package com.uniforex.apexdata.repository;

import com.uniforex.apexdata.model.entity.CotReportEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CotReportRepository extends JpaRepository<CotReportEntity, Long> {

    Optional<CotReportEntity> findBySymbolAndReportDate(String symbol, LocalDate reportDate);

    List<CotReportEntity> findBySymbolOrderByReportDateDesc(String symbol, Pageable pageable);
}