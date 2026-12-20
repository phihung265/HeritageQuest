CREATE TABLE accounts (
  userId TEXT PRIMARY KEY, name TEXT NOT NULL, email TEXT UNIQUE, verifier TEXT,
  role TEXT NOT NULL DEFAULT 'TOURIST' CHECK(role IN ('TOURIST','ORGANIZER','ADMIN')),
  CHECK((email IS NULL) = (verifier IS NULL))
);
CREATE TABLE sessions (
  id TEXT PRIMARY KEY, owner TEXT NOT NULL REFERENCES accounts(userId),
  refresh TEXT NOT NULL UNIQUE, expires INTEGER NOT NULL
);
CREATE INDEX owner_sessions ON sessions(owner);
CREATE INDEX session_expiry ON sessions(expires);
CREATE TABLE catalog (
  kind TEXT NOT NULL CHECK(kind IN ('point','tour','badge')),
  id TEXT NOT NULL, doc TEXT NOT NULL CHECK(json_valid(doc)),
  PRIMARY KEY(kind,id)
);
CREATE TABLE journeys (
  player TEXT NOT NULL REFERENCES accounts(userId),
  tour TEXT NOT NULL, joined_at TEXT NOT NULL,
  PRIMARY KEY (player,tour)
);
CREATE TABLE visits (
  player TEXT NOT NULL, tour TEXT NOT NULL, quest TEXT NOT NULL,
  points INTEGER NOT NULL CHECK(points BETWEEN 0 AND 10000),
  checked_at TEXT NOT NULL, attempt TEXT NOT NULL,
  request_hash TEXT NOT NULL, distance_m REAL NOT NULL,
  PRIMARY KEY (player,quest), UNIQUE (player,attempt),
  FOREIGN KEY (player,tour) REFERENCES journeys(player,tour)
);
CREATE INDEX tour_scores ON visits(tour,player,points);
CREATE TABLE awards (
  player TEXT NOT NULL REFERENCES accounts(userId), code TEXT NOT NULL,
  earned_at TEXT NOT NULL, PRIMARY KEY(player,code)
);
