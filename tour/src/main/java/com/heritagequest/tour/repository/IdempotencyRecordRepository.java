package com.heritagequest.tour.repository;
import com.heritagequest.tour.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord,String>{
 boolean existsByIdemKeyAndEndpoint(String idemKey,String endpoint);
}
