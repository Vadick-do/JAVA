BEGIN;

LOCK TABLE resources IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO resources (name, type, capacity)
SELECT sample.name, sample.type, sample.capacity
FROM (VALUES ('Столик у окна', 'TABLE', 4), ('Переговорная', 'MEETING_ROOM', 8))
    AS sample(name, type, capacity)
WHERE NOT EXISTS (SELECT 1 FROM resources r WHERE r.name = sample.name AND r.type = sample.type);

INSERT INTO slots (resource_id, starts_at, ends_at)
SELECT r.id, hours.starts_at, hours.starts_at + INTERVAL '1 hour'
FROM resources r
CROSS JOIN generate_series(date_trunc('hour', CURRENT_TIMESTAMP, 'UTC') + INTERVAL '1 hour',
    date_trunc('hour', CURRENT_TIMESTAMP, 'UTC') + INTERVAL '12 hours', INTERVAL '1 hour') AS hours(starts_at)
WHERE r.active AND (r.name, r.type) IN (('Столик у окна', 'TABLE'), ('Переговорная', 'MEETING_ROOM'))
ON CONFLICT (resource_id, starts_at) DO NOTHING;

COMMIT;

SELECT s.id AS slot_id, r.name AS resource, s.starts_at AS starts_at_utc
FROM slots s
JOIN resources r ON r.id = s.resource_id
WHERE r.active AND (r.name, r.type) IN (('Столик у окна', 'TABLE'), ('Переговорная', 'MEETING_ROOM'))
    AND s.starts_at > CURRENT_TIMESTAMP
    AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.slot_id = s.id
        AND (b.status = 'CONFIRMED' OR (b.status = 'HOLD' AND b.expires_at > CURRENT_TIMESTAMP)))
ORDER BY s.starts_at, r.id
LIMIT 8;
