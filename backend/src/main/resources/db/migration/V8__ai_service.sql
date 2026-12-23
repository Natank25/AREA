-- The AI service: its Reactions call the internal AI service. It needs no user connection.
INSERT INTO catalog.services (key, requires_oauth) VALUES ('ai', false);
