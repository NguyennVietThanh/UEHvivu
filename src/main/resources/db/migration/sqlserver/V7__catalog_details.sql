-- Destinations become data (name, region, cover image) instead of a list hard-coded in Java.
CREATE TABLE destinations (code NVARCHAR(30) NOT NULL PRIMARY KEY, name NVARCHAR(60) NOT NULL, region NVARCHAR(20) NOT NULL, tagline NVARCHAR(160) NOT NULL, image_key NVARCHAR(20) NOT NULL, sort_order INT NOT NULL);
-- Tour facts shown on cards and the detail page. Lists (highlights, includes, excludes) are one item per line.
ALTER TABLE offers ADD
  departure NVARCHAR(60) NOT NULL CONSTRAINT df_offers_departure DEFAULT N'TP. Hồ Chí Minh',
  transport NVARCHAR(40) NOT NULL CONSTRAINT df_offers_transport DEFAULT N'Xe du lịch',
  badge NVARCHAR(30) NOT NULL CONSTRAINT df_offers_badge DEFAULT N'',
  highlights NVARCHAR(1000) NOT NULL CONSTRAINT df_offers_highlights DEFAULT N'',
  includes NVARCHAR(1500) NOT NULL CONSTRAINT df_offers_includes DEFAULT N'',
  excludes NVARCHAR(1000) NOT NULL CONSTRAINT df_offers_excludes DEFAULT N'';
GO
CREATE TABLE itinerary_days (id BIGINT IDENTITY PRIMARY KEY, offer_id BIGINT NOT NULL REFERENCES offers(id), day_no INT NOT NULL, title NVARCHAR(160) NOT NULL, meals NVARCHAR(60) NOT NULL, body NVARCHAR(2000) NOT NULL);
CREATE INDEX ix_itinerary_offer ON itinerary_days(offer_id, day_no);
GO
