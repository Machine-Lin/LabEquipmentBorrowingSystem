package com.example.labequipmentborrowingsystem.overdue.repository;

import com.example.labequipmentborrowingsystem.overdue.entity.OverdueReminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface OverdueReminderRepository extends JpaRepository<OverdueReminder, Long>, JpaSpecificationExecutor<OverdueReminder> {

    List<OverdueReminder> findByBorrowRecordId(Long borrowRecordId);

    long countByBorrowRecordId(Long borrowRecordId);

    List<OverdueReminder> findByRemindTimeBetween(LocalDateTime start, LocalDateTime end);

    List<OverdueReminder> findByBorrowRecordIdInAndRemindType(Collection<Long> borrowRecordIds, String remindType);

    boolean existsByBorrowRecordIdAndRemindTypeAndRemindTimeBetween(Long borrowRecordId, String remindType,
                                                                    LocalDateTime start, LocalDateTime end);
}