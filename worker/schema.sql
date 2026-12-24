CREATE TABLE IF NOT EXISTS region_schedules (
  region TEXT PRIMARY KEY,
  payload TEXT NOT NULL,
  source TEXT NOT NULL DEFAULT 'desvitlo',
  fetched_at TEXT NOT NULL
);
