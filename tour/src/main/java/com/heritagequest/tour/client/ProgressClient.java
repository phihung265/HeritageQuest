package com.heritagequest.tour.client;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.util.Map;
/** Báo Progress Service tổng số quest: PUT /internal/v1/progress/tours/{tourId}/quest-count {totalQuests}
 *  (đề xuất contract v1.1, Progress đã implement). Best-effort: lỗi chỉ log, không làm hỏng thao tác tour;
 *  Progress vẫn lấy được số qua GET /internal/v1/tours/{tourId}/quest-count của service này. */
@Component
public class ProgressClient{
 private static final Logger log=LoggerFactory.getLogger(ProgressClient.class);
 private final RestTemplate http;
 public ProgressClient(){
  var factory=new SimpleClientHttpRequestFactory();
  factory.setConnectTimeout(1500);
  factory.setReadTimeout(3000);
  http=new RestTemplate(factory);
 }
 @Value("${heritage.progress-service.url:http://progress:8083}") private String base;
 @Value("${heritage.progress-service.notify-enabled:false}") private boolean enabled;
 public void notifyQuestCount(String tourId,long total){
  if(!enabled) return;
  try{ http.exchange(base+"/internal/v1/progress/tours/"+tourId+"/quest-count",HttpMethod.PUT,
    new HttpEntity<>(Map.of("totalQuests",total),headers()),String.class);
  }catch(Exception e){ log.warn("Không báo được quest-count tour {} sang Progress ({}): {}",tourId,base,e.getMessage()); }
 }
 private HttpHeaders headers(){HttpHeaders h=new HttpHeaders();h.setContentType(MediaType.APPLICATION_JSON);return h;}
}
