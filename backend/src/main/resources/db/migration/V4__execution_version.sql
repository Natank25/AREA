-- Optimistic lock of an execution: each update increments it, and an update made from an older
-- read is refused. A worker that lost its job, or any other writer working from an old read (such
-- as a request cancelling the execution while a worker finishes it), cannot overwrite a newer state.
ALTER TABLE execution.executions
    ADD COLUMN version bigint NOT NULL DEFAULT 0;
