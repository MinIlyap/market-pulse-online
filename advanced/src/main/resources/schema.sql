CREATE TABLE IF NOT EXISTS subscriptions
(
    user_id
    text
    NOT
    NULL,
    ticker
    text
    COLLATE
    "C"
    NOT
    NULL,
    PRIMARY
    KEY
(
    user_id,
    ticker
)
    );

CREATE TABLE IF NOT EXISTS subscription_events
(
    event_id
    bigint
    GENERATED
    ALWAYS AS
    IDENTITY
    PRIMARY
    KEY,
    user_id
    text
    NOT
    NULL,
    ticker
    text
    COLLATE
    "C"
    NOT
    NULL,
    event_type
    text
    NOT
    NULL
    CHECK
(
    event_type =
    'CREATED'
),
    created_at timestamptz NOT NULL DEFAULT current_timestamp,
    FOREIGN KEY
(
    user_id,
    ticker
) REFERENCES subscriptions
(
    user_id,
    ticker
)
    );
