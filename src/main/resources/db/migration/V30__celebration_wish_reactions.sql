-- A wish is now a message with an optional emoji reaction and/or app sticker, instead of a fixed gift.
-- The app decides what reactions and stickers exist; the server only stores them.

ALTER TABLE celebration_wishes
    ADD COLUMN reaction varchar(32),
    ADD COLUMN sticker  varchar(40);

-- Keep what earlier wishes looked like.
UPDATE celebration_wishes SET reaction = CASE gift
    WHEN 'CAKE'    THEN '🎂'
    WHEN 'FLOWERS' THEN '💐'
    WHEN 'COFFEE'  THEN '☕'
    WHEN 'BALLOON' THEN '🎈'
    WHEN 'TROPHY'  THEN '🏆'
    WHEN 'HEART'   THEN '❤️'
    WHEN 'CLAP'    THEN '👏'
    WHEN 'STAR'    THEN '⭐'
END;
UPDATE celebration_wishes
SET message = CASE occasion WHEN 'BIRTHDAY' THEN 'Happy birthday!' ELSE 'Congratulations!' END
WHERE message IS NULL OR btrim(message) = '';

ALTER TABLE celebration_wishes
    DROP CONSTRAINT celebration_wishes_gift_check,
    DROP COLUMN gift,
    ALTER COLUMN message SET NOT NULL,
    ADD CONSTRAINT celebration_wishes_sticker_check CHECK (sticker ~ '^[a-z0-9]+(-[a-z0-9]+)*$');
