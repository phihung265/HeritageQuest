-- Nullable so requests served by the previous Worker remain valid during rollout.
ALTER TABLE visits ADD COLUMN checkin_id TEXT;
CREATE UNIQUE INDEX visit_receipt ON visits(checkin_id) WHERE checkin_id IS NOT NULL;
CREATE INDEX player_tour_visits ON visits(player,tour);

-- Award only on a newly accepted visit. A retry must never grant new badges.
CREATE TRIGGER visit_awards AFTER INSERT ON visits
BEGIN
  INSERT OR IGNORE INTO awards(player,code,earned_at)
  SELECT NEW.player, b.id, NEW.checked_at
  FROM catalog AS b
  WHERE b.kind='badge' AND json_extract(b.doc,'$.active')=1
    AND CASE json_extract(b.doc,'$.rule')
      WHEN 'QUEST_COUNT' THEN
        (SELECT count(*) FROM visits WHERE player=NEW.player) >= json_extract(b.doc,'$.threshold')
      WHEN 'TOUR_COMPLETED' THEN
        (SELECT count(*) FROM visits WHERE player=NEW.player AND tour=NEW.tour) =
        (SELECT json_array_length(doc,'$.quests') FROM catalog WHERE kind='tour' AND id=NEW.tour)
      ELSE 0 END;
END;
