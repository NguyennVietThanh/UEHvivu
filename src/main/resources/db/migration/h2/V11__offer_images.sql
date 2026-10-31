CREATE TABLE offer_images (offer_id BIGINT PRIMARY KEY REFERENCES offers(id), image_data BLOB NOT NULL);
