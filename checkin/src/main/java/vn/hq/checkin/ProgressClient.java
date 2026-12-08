package vn.hq.checkin;

import java.util.Map;

interface ProgressClient {
    void send(Map<String,Object> event);
}
