CREATE TABLE offer_gallery (offer_id BIGINT NOT NULL REFERENCES offers(id), position INT NOT NULL CHECK(position BETWEEN 2 AND 5), image_data BLOB NOT NULL, PRIMARY KEY(offer_id, position));
