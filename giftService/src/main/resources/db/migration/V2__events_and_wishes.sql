CREATE TABLE gift_event (
    id UUID PRIMARY KEY,
    group_id UUID NOT NULL REFERENCES gift_group(id),
    title VARCHAR(150) NOT NULL,
    description VARCHAR(2000),
    event_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','WISHES_OPEN','GIFTING','ARCHIVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX group_events ON gift_event(group_id, created_at, id);
CREATE TABLE event_recipient (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES gift_event(id),
    user_id UUID NOT NULL,
    UNIQUE (event_id, user_id)
);
CREATE TABLE gift_wish (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES gift_event(id),
    recipient_id UUID NOT NULL,
    title VARCHAR(150) NOT NULL,
    url VARCHAR(2000),
    price NUMERIC(12,2) CHECK (price >= 0),
    currency VARCHAR(3),
    comment VARCHAR(2000),
    received BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (event_id, recipient_id) REFERENCES event_recipient(event_id, user_id)
);
CREATE INDEX event_wishes ON gift_wish(event_id, created_at, id);
CREATE TABLE gift_reservation (
    wish_id UUID PRIMARY KEY REFERENCES gift_wish(id) ON DELETE CASCADE,
    giver_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX giver_reservations ON gift_reservation(giver_id);
