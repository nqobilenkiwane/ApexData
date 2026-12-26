package com.uniforex.apexdata.repository;

import com.uniforex.apexdata.model.entity.CalendarEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalendarEventRepository extends JpaRepository<CalendarEventEntity, String> {
    List<CalendarEventEntity> findByCurrency(String currency);
}