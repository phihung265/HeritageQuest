package com.heritagequest.tour.entity;
import jakarta.persistence.*;import java.time.Instant;
/** Lưu Idempotency-Key của API ghi (contract v1.0 mục 2) để không xử lý trùng khi retry. */
@Entity @Table(name="idempotency_keys",uniqueConstraints=@UniqueConstraint(name="UQ_idem_key_endpoint",columnNames={"idem_key","endpoint"}))
public class IdempotencyRecord{
 @Id @Column(length=36) private String id;
 @Column(name="idem_key",nullable=false,length=128) private String idemKey;
 @Column(nullable=false,length=200) private String endpoint;
 @Column(name="created_at",nullable=false) private Instant createdAt;
 public IdempotencyRecord(){}
 public String getId(){return id;} public void setId(String v){id=v;}
 public String getIdemKey(){return idemKey;} public void setIdemKey(String v){idemKey=v;}
 public String getEndpoint(){return endpoint;} public void setEndpoint(String v){endpoint=v;}
 public Instant getCreatedAt(){return createdAt;} public void setCreatedAt(Instant v){createdAt=v;}
}
