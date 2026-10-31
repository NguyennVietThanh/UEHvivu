ALTER TABLE offers ADD CONSTRAINT fk_offers_destination FOREIGN KEY(destination) REFERENCES destinations(code);
ALTER TABLE resources ADD CONSTRAINT fk_resources_destination FOREIGN KEY(destination) REFERENCES destinations(code);
ALTER TABLE itinerary_days ADD CONSTRAINT uq_itinerary_day UNIQUE(offer_id, day_no);
