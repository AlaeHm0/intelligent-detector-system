-- ─────────────────────────────────────────────────────────────────────────
-- V2: Seed a few rooms so the dashboard shows tiles before any sensor data.
-- Rooms also auto-register on first reading (see RoomService), so this is just
-- a convenience for demos. Idempotent via ON CONFLICT.
-- ─────────────────────────────────────────────────────────────────────────
INSERT INTO rooms (code, name, floor) VALUES
    ('Room_A', 'Server Room A', 1),
    ('Room_B', 'Laboratory B',  1),
    ('Room_C', 'Office C',       2),
    ('Room_D', 'Storage D',      2)
ON CONFLICT (code) DO NOTHING;
