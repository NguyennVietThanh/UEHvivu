-- Staff can lock a customer account: no new sign-in, and open sessions end on their next request.
ALTER TABLE accounts ADD locked BOOLEAN DEFAULT FALSE NOT NULL;
