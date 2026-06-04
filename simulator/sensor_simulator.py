#!/usr/bin/env python3
"""
Intelligent Detector System — sensor simulator.

Simulates one detector per room sending readings to the Laravel-style ingestion
endpoint. Each room follows a smooth baseline temperature with small noise, and
occasionally an anomaly (a heat spike) is injected so the AI flips the room to
WARNING/DANGER — useful for demos.

Usage:
    python sensor_simulator.py
    python sensor_simulator.py --url http://localhost:8080 --interval 3 --rooms Room_A Room_B
    python sensor_simulator.py --anomaly-chance 0.1

Env overrides: IDS_URL, IDS_INTERVAL
"""
import argparse
import os
import random
import sys
import time
from datetime import datetime, timezone

import requests

DEFAULT_ROOMS = ["Room_A", "Room_B", "Room_C", "Room_D"]


class RoomState:
    """Holds the slowly-evolving baseline for one room."""

    def __init__(self, code: str):
        self.code = code
        self.temp = random.uniform(21.0, 26.0)
        self.humidity = random.uniform(40.0, 60.0)
        self.spike_remaining = 0  # readings left in an active anomaly

    def next_reading(self, anomaly_chance: float) -> dict:
        # Random walk around the baseline.
        self.temp += random.uniform(-0.8, 0.8)

        # Occasionally start a heat anomaly that ramps up over several readings.
        if self.spike_remaining == 0 and random.random() < anomaly_chance:
            self.spike_remaining = random.randint(4, 7)
        if self.spike_remaining > 0:
            self.temp += random.uniform(4.0, 7.0)  # rapid rise
            self.spike_remaining -= 1

        # Keep within believable bounds and cool back down gently.
        self.temp = max(18.0, min(95.0, self.temp))
        if self.spike_remaining == 0 and self.temp > 30:
            self.temp -= 0.5  # passive cooling toward baseline

        self.humidity = max(25.0, min(85.0, self.humidity + random.uniform(-2, 2)))

        health = "OK"
        roll = random.random()
        if roll > 0.985:
            health = "FAULT"
        elif roll > 0.95:
            health = "DEGRADED"

        return {
            "room_id": self.code,
            "temperature": round(self.temp, 1),
            "humidity": round(self.humidity, 1),
            "motion": random.random() < 0.4,
            "device_health": health,
            "recorded_at": datetime.now(timezone.utc).isoformat(),
        }


def parse_args() -> argparse.Namespace:
    p = argparse.ArgumentParser(description="IDS sensor simulator")
    p.add_argument("--url", default=os.getenv("IDS_URL", "http://localhost:8080"),
                   help="Base URL of the IDS app (default: http://localhost:8080)")
    p.add_argument("--interval", type=float, default=float(os.getenv("IDS_INTERVAL", "3")),
                   help="Seconds between full sweeps of all rooms (default: 3)")
    p.add_argument("--rooms", nargs="+", default=DEFAULT_ROOMS,
                   help="Room codes to simulate")
    p.add_argument("--anomaly-chance", type=float, default=0.06,
                   help="Per-reading probability of starting a heat anomaly (default: 0.06)")
    return p.parse_args()


def main() -> int:
    args = parse_args()
    endpoint = args.url.rstrip("/") + "/api/v1/readings"
    rooms = [RoomState(code) for code in args.rooms]

    print(f"▶ Sending readings for {len(rooms)} room(s) to {endpoint} every {args.interval}s")
    print("  Press Ctrl+C to stop.\n")

    try:
        while True:
            for room in rooms:
                payload = room.next_reading(args.anomaly_chance)
                try:
                    resp = requests.post(endpoint, json=payload, timeout=5)
                    flag = "🔥" if payload["temperature"] >= 65 else ("⚠ " if payload["temperature"] >= 50 else "  ")
                    status = resp.status_code
                    print(f"{flag} {payload['room_id']:<8} {payload['temperature']:>5}°C "
                          f"hum {payload['humidity']:>4}% motion={str(payload['motion']):<5} "
                          f"health={payload['device_health']:<8} -> HTTP {status}")
                except requests.RequestException as exc:
                    print(f"  {payload['room_id']:<8} POST failed: {exc}", file=sys.stderr)
            time.sleep(args.interval)
    except KeyboardInterrupt:
        print("\n■ Stopped.")
        return 0


if __name__ == "__main__":
    raise SystemExit(main())
