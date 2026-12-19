param(
    [switch]$Web,
    [string]$BaseUrl,
    [string]$PoiId = 'poi-001'
)
$ErrorActionPreference = 'Stop'
$compose = @('compose')
if ($Web) {
    $compose += @('-p','heritagequest-web','-f','compose.yaml','-f','compose.progress.yaml',
                  '-f','compose.deploy.yaml','--profile','fixture')
}
if (!$BaseUrl) {
    $BaseUrl = docker @compose exec -T checkin printenv POI_URL
    if ($LASTEXITCODE -ne 0 -or !$BaseUrl) { throw 'Chưa lấy được POI_URL từ Check-in. Truyền -BaseUrl để thử trực tiếp.' }
}

# Run in the project network so Docker DNS and host.docker.internal match the demo.
@'
import json, math, sys
from urllib.parse import quote
from urllib.request import Request, urlopen

base, poi_id = sys.argv[1:]
url = base.rstrip("/") + "/internal/v1/pois/" + quote(poi_id, safe="") + "/geofence"
request = Request(url, headers={"Content-Type": "application/json", "Accept": "application/json"})
with urlopen(request, timeout=5) as response:
    if response.status != 200:
        sys.exit(f"Expected HTTP 200, received {response.status}")
    envelope = json.load(response)
poi = envelope.get("data")
if envelope.get("success") is not True or not isinstance(poi, dict):
    sys.exit("Expected a success envelope with a POI object")
if poi.get("poiId") != poi_id or poi.get("status") != "ACTIVE" or not isinstance(poi.get("name"), str) or not poi["name"].strip():
    sys.exit("Expected the requested active demo POI with a name")
def number(field):
    value = poi.get(field)
    if type(value) not in (int, float) or not math.isfinite(value):
        sys.exit(f"Invalid numeric field: {field}")
    return value
lat, lon, radius = number("latitude"), number("longitude"), number("geofenceRadius")
if not (-90 <= lat <= 90 and -180 <= lon <= 180 and radius > 0):
    sys.exit("Invalid POI coordinates or radius")
print(f"PASS {poi_id} ({poi['name']}), GPS {lat}, {lon}, radius {radius} m")
'@ | docker @compose run --rm --no-deps -T fixtures python - $BaseUrl $PoiId
if ($LASTEXITCODE -ne 0) { throw 'Kiểm tra POI thất bại.' }
