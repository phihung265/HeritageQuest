"""Local contract fixtures. No ports published. A single mounted SQLite file deduplicates Progress receipts."""
import json
import re
import sqlite3
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

POI = dict(poiId="poi-001", name="Khuê Văn Các", latitude=21.0285866, longitude=105.8358909, geofenceRadius=50, status="ACTIVE")

class Handler(BaseHTTPRequestHandler):
    def reply(self, status, value):
        body = json.dumps(value).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def ok(self, data):
        self.reply(200, dict(success=True, data=data))

    def error(self, status, code, message):
        from datetime import datetime, timezone
        self.reply(status, dict(success=False, error=dict(code=code, message=message, details=[],
                  path=urlparse(self.path).path, timestamp=datetime.now(timezone.utc).isoformat())))

    def do_GET(self):
        url = urlparse(self.path)
        if url.path in ["/api/v1/pois/poi-001", "/internal/v1/pois/poi-001/geofence"]:
            return self.ok(POI)
        if url.path == "/internal/v1/pois/poi-maintenance/geofence":
            return self.ok(dict(POI, poiId="poi-maintenance", status="INACTIVE"))
        if url.path == "/api/v1/tours":
            return self.ok([dict(tourId="tour-101", name="Văn Miếu · Bản thử", joined=True)])
        if url.path == "/api/v1/tours/tour-101":
            return self.ok(dict(tourId="tour-101", joined=True, completed=[], fixture=True, quests=[
                dict(questId="quest-201", poiId="poi-001", questOrder=1, expectedPoints=50, active=True)]))
        quest = re.fullmatch(r"/internal/v1/tours/tour-101/quests/(quest-20[123])/verify", url.path)
        if quest:
            user = parse_qs(url.query).get("userId", [""])[0]
            q = quest.group(1)
            return self.ok(dict(tourId="tour-101", questId=q, userId=user, poiId="poi-maintenance" if q=="quest-203" else "poi-001",
                       isParticipant=user!="guest", questOrder=1, isActive=q!="quest-202", expectedPoints=50))
        self.error(404,"NOT_FOUND","Fixture không tồn tại.")

    def do_POST(self):
        if self.path != "/internal/v1/progress/check-in":
            return self.error(404,"NOT_FOUND","Fixture không tồn tại.")
        try:
            event = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
            key = self.headers["Idempotency-Key"]
            required = {"checkInId","userId","tourId","questId","poiId","verifiedAt","earnedPoints"}
            if set(event) != required or not key or key != event["checkInId"]:
                raise ValueError()
            payload = json.dumps(event,sort_keys=True)
            with sqlite3.connect("/state/receipts.db") as db:
                db.execute("CREATE TABLE IF NOT EXISTS receipts (id TEXT PRIMARY KEY, payload TEXT NOT NULL)")
                db.execute("INSERT OR IGNORE INTO receipts VALUES (?,?)",(key,payload))
                if db.execute("SELECT payload FROM receipts WHERE id=?",(key,)).fetchone()[0] != payload:
                    return self.error(409,"EVENT_CONFLICT","Sự kiện xung đột.")
            # An operator arms this one-shot fault inside the demo container.
            # Drop the reply only after the receipt transaction has committed.
            if re.fullmatch(r"lost-ack-[0-9a-f]{32}", event["userId"]):
                marker = Path("/tmp") / event["userId"]
                try:
                    marker.unlink()
                except FileNotFoundError:
                    pass
                else:
                    self.close_connection = True
                    return
            self.ok(dict(tourProgressPercent=33.3,questStatus="COMPLETED",unlockedContentIds=["cnt-001"],isTourCompleted=False))
        except (ValueError, TypeError, KeyError):
            self.error(400,"BAD_REQUEST","Sự kiện không đúng định dạng.")

ThreadingHTTPServer(("0.0.0.0", 8080), Handler).serve_forever()
