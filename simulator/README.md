# Sensor Simulator

Simulates room detectors posting readings to the IDS ingestion API.

## Setup

```bash
cd simulator
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

## Run

```bash
# Defaults: 4 rooms, every 3s, against http://localhost:8080
python sensor_simulator.py

# Custom
python sensor_simulator.py --url http://localhost:8080 --interval 2 \
    --rooms Room_A Room_B Room_C --anomaly-chance 0.1
```

Each room walks a baseline temperature with noise and occasionally injects a
heat **anomaly** (rapid rise) so the AI flips the room to `WARNING`/`DANGER`,
which you can watch live on the dashboard at <http://localhost:8080/>.
