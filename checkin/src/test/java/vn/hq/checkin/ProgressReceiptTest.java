package vn.hq.checkin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class ProgressReceiptTest {
    @ParameterizedTest
    @CsvSource({
            "200,true,COMPLETED,true",
            "201,true,COMPLETED,true",
            "202,true,COMPLETED,false",
            "200,true,IN_PROGRESS,false",
            "200,false,COMPLETED,false",
            "200,true,,false"
    })
    void requiresConfirmationBeforeMarkingSynced(int status, boolean success, String questStatus,
                                                 boolean accepted) throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var mapper=new ObjectMapper();
        var data=questStatus==null ? Map.of() : Map.of("questStatus",questStatus);
        byte[] body=mapper.writeValueAsBytes(Map.of("success",success,"data",data));
        server.createContext("/internal/v1/progress/check-in",exchange->{
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(status,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            String url="http://127.0.0.1:"+server.getAddress().getPort();
            var client=new HttpPartners(mapper,url,url,url);
            var event=Map.<String,Object>of("checkInId","54571206-fa72-4da9-997b-f867feb20904");
            if (accepted) assertDoesNotThrow(()->client.send(event));
            else assertEquals(502,assertThrows(Fault.class,()->client.send(event)).status);
        } finally {
            server.stop(0);
        }
    }
}
