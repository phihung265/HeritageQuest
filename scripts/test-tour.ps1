param(
    [switch]$Web,
    [string]$BaseUrl,
    [string]$TourId = 'tour-101',
    [string]$QuestId = 'quest-201',
    [string]$UserId = 'usr-888',
    [string]$ExpectedPoiId = 'poi-001'
)
$ErrorActionPreference = 'Stop'
$compose = @('compose')
if ($Web) {
    $compose += @('-p','heritagequest-web','-f','compose.yaml','-f','compose.progress.yaml',
                  '-f','compose.deploy.yaml','--profile','fixture')
}
if (!$BaseUrl) {
    $BaseUrl = docker @compose exec -T checkin printenv TOUR_URL
    if ($LASTEXITCODE -or !$BaseUrl) { throw 'Truyền -BaseUrl hoặc khởi động Check-in để đọc TOUR_URL.' }
}

# usr-888 has already completed quest-201 in the integrated seed.
if ($BaseUrl.TrimEnd('/') -eq 'http://tour:8082' -and $UserId -eq 'usr-888' -and $TourId -eq 'tour-101' -and
    !$PSBoundParameters.ContainsKey('QuestId')) {
    $QuestId = 'quest-202'
    if (!$PSBoundParameters.ContainsKey('ExpectedPoiId')) { $ExpectedPoiId = 'poi-002' }
}

# Execute from the same Docker network as Check-in using the demo Python runner.
@"
import json, sys
from urllib.parse import quote, urlencode
from urllib.request import Request, urlopen

base, tour_id, quest_id, user_id, poi_id = sys.argv[1:]
path = "/internal/v1/tours/{}/quests/{}/verify".format(quote(tour_id, safe=""), quote(quest_id, safe=""))
url = base.rstrip("/") + path + "?" + urlencode({"userId": user_id})
with urlopen(Request(url, headers={"Content-Type":"application/json", "Accept":"application/json"}), timeout=5) as response:
    if response.status != 200:
        sys.exit(f"Expected HTTP 200, got {response.status}")
    envelope = json.load(response)
if not isinstance(envelope, dict) or envelope.get("success") is not True or not isinstance(envelope.get("data"), dict):
    sys.exit("Invalid success envelope")
quest = envelope["data"]
expected = {"tourId":tour_id, "questId":quest_id, "userId":user_id, "poiId":poi_id}
for field, value in expected.items():
    if quest.get(field) != value:
        sys.exit(f"{field}: expected {value!r}, got {quest.get(field)!r}")
if quest.get("isParticipant") is not True or quest.get("isActive") is not True:
    sys.exit("Demo requires an enrolled user and an active quest")
if type(quest.get("questOrder")) is not int or quest["questOrder"] < 1 or type(quest.get("expectedPoints")) is not int:
    sys.exit("Invalid questOrder or expectedPoints")
print(f"PASS {user_id} joined {tour_id}, {quest_id} refers to {poi_id}, order={quest['questOrder']}, points={quest['expectedPoints']}")
"@ | docker @compose run --rm --no-deps -T fixtures python - $BaseUrl $TourId $QuestId $UserId $ExpectedPoiId
if ($LASTEXITCODE) { throw 'Kiểm tra dữ liệu Tour & Quest thất bại.' }
