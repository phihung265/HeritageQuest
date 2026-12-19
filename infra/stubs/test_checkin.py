"""Run inside fixtures with docker compose exec -T fixtures python /stubs/test_checkin.py"""
import json
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from urllib.error import HTTPError
from urllib.request import Request, urlopen

user = str(uuid.uuid4())
key = str(uuid.uuid4())
visit = dict(tourId="tour-101", questId="quest-201", latitude=21.0285866, longitude=105.8358909,
             accuracy=5, capturedAt=datetime.now(timezone.utc).isoformat())

def submit(k, payload):
    req = Request("http://checkin:8080/api/v1/checkin/verify", data=json.dumps(payload).encode(),
                  headers={"Content-Type":"application/json","X-User-Id":user,"Idempotency-Key":k})
    try:
        with urlopen(req,timeout=12) as res:
            return res.status, res.read()
    except HTTPError as e:
        return e.code, e.read()

with ThreadPoolExecutor(max_workers=2) as pool:
    replies = list(pool.map(lambda _:submit(key,visit),range(2)))
assert replies[0][0] == 201, replies
assert replies[0] == replies[1], replies
assert submit(key,dict(visit,accuracy=8))[0] == 409
assert submit(str(uuid.uuid4()),visit)[0] == 409
bad = str(uuid.uuid4())
outside = dict(visit,latitude=22)
denied = submit(bad,outside)
assert denied[0] == 422 and json.loads(denied[1])["error"]["code"]=="GEOFENCE_OUT_OF_RANGE", denied
assert submit(bad,outside)==denied
print("PASS concurrent replay, changed payload, completed quest and rejected replay")
