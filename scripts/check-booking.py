"""Exercise the running local sample API using its seeded vet and pet IDs."""
import json
import sys
from datetime import date, timedelta
from urllib.request import Request, urlopen
from urllib.error import HTTPError

port = int(sys.argv[1]) if len(sys.argv) > 1 else 9966
base = f"http://127.0.0.1:{port}/clinic-appointment-management/api/appointments"

def call(method, suffix, status, data=None):
    payload = json.dumps(data).encode() if data else None
    req = Request(base + suffix, data=payload, method=method, headers={"Content-Type":"application/json"})
    try:
        response = urlopen(req, timeout=10)
    except HTTPError as error:
        response = error
    with response:
        body = response.read()
        if response.status != status:
            raise AssertionError((method, suffix, response.status, body[:300]))
        return json.loads(body) if body else None

options = call("GET", "/options", 200)
day = date.fromisoformat(options["today"]) + timedelta(days=1)
query = f"/slots?date={day}&vetId=1&petId=1"
slots = call("GET", query, 200)
time = next(row["time"] for row in slots if row["status"] == "Available")
data = dict(date=str(day), time=time, vetId=1, petId=1)
created = call("POST", "", 201, data)
try:
    call("POST", "", 409, dict(data, petId=2))
    call("POST", "", 409, dict(data, vetId=2))
    assert any(item["id"] == created["id"] for item in call("GET", f"?date={day}", 200))
finally:
    call("DELETE", "/" + created["id"], 204)
assert any(s["time"] == time and s["status"] == "Available" for s in call("GET", query, 200))
print("Passed booking, vet conflict, pet conflict, schedule, cancellation and re-opening checks.")
