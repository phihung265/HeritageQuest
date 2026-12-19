package com.heritagequest.tour.service;
import com.heritagequest.tour.common.BusinessException;
import com.heritagequest.tour.entity.IdempotencyRecord;
import com.heritagequest.tour.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;
/**
 * Idempotency-Key bắt buộc với API ghi (contract v1.0 mục 2).
 * Thiếu header -> 400. Key đã dùng cho cùng endpoint -> 409 IDEMPOTENCY_KEY_REUSED
 * (client retry phải dùng key mới nếu là thao tác mới; join tour tự nó đã idempotent
 * theo cặp tour/user nên controller join kiểm tra key nhưng vẫn trả kết quả tham gia).
 */
@Service
public class IdempotencyService{
 private final IdempotencyRecordRepository repo;
 public IdempotencyService(IdempotencyRecordRepository r){repo=r;}
 public static String requireKey(String key){
  if(key==null||key.isBlank()) throw BusinessException.badRequest("Thiếu header bắt buộc: Idempotency-Key.");
  if(key.trim().length()>128) throw BusinessException.badRequest("Idempotency-Key tối đa 128 ký tự.");
  return key.trim();}
 /** Ghi nhận key; trả true nếu key mới, false nếu đã từng dùng cho endpoint này. */
 @Transactional public boolean claim(String key,String endpoint){
  String k=requireKey(key);
  if(repo.existsByIdemKeyAndEndpoint(k,endpoint)) return false;
  IdempotencyRecord r=new IdempotencyRecord();r.setId(UUID.randomUUID().toString());
  r.setIdemKey(k);r.setEndpoint(endpoint);r.setCreatedAt(Instant.now());repo.save(r);return true;}
 /** Cho API ghi thông thường: key trùng -> 409. */
 @Transactional public void claimOrConflict(String key,String endpoint){
  if(!claim(key,endpoint)) throw new BusinessException("IDEMPOTENCY_KEY_REUSED",
   org.springframework.http.HttpStatus.CONFLICT,"Idempotency-Key đã được dùng cho thao tác này, không xử lý lại.");}
}
