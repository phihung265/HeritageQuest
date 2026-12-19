package com.heritagequest.tour.service;
import com.heritagequest.tour.common.BusinessException;
import com.heritagequest.tour.repository.IdempotencyRecordRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class IdempotencyServiceTest{
 IdempotencyRecordRepository repo=mock(IdempotencyRecordRepository.class);
 IdempotencyService svc=new IdempotencyService(repo);
 @Test void missingKey400(){assertEquals(400,assertThrows(BusinessException.class,()->svc.claim(null,"POST x")).getHttpStatus().value());}
 @Test void oversizedKeyRejectedBeforeDatabase(){
  assertEquals(400,assertThrows(BusinessException.class,()->svc.claim("a".repeat(129),"POST x")).getHttpStatus().value());
  verifyNoInteractions(repo);
 }
 @Test void newKeyClaimed(){when(repo.existsByIdemKeyAndEndpoint("k1","POST x")).thenReturn(false);assertTrue(svc.claim("k1","POST x"));}
 @Test void reusedKeyConflict(){when(repo.existsByIdemKeyAndEndpoint("k1","POST x")).thenReturn(true);
  BusinessException e=assertThrows(BusinessException.class,()->svc.claimOrConflict("k1","POST x"));
  assertEquals(409,e.getHttpStatus().value());assertEquals("IDEMPOTENCY_KEY_REUSED",e.getCode());}
}
