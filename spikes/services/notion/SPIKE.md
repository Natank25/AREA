# Notion - Service with OAuth 2.0

Goal: check that Notion can be an AREA service. Connect a user with OAuth 2.0, run the planned reactions,
and detect new items by polling.

Time to do it from scratch (estimate): about 45 minutes. No code is kept: the calls are in "Repeat".

## What was done

- Created an OAuth connection in the Notion developer tools. Redirect URI: `http://localhost:8080/callback`.
  Notion accepts `http://localhost` for tests.
- Ran the OAuth flow in a browser. The user chose one page to share. A local listener got the `code`.
  The `state` value came back unchanged.
- Exchanged the code for tokens (`POST /v1/oauth/token`, HTTP Basic with the client ID and secret).
- Created a database in the shared page with the API.
- Reaction "create a page": created 3 pages. The title came from `{{ trigger.subject }}`, replaced with a test value.
- Reaction "append a paragraph": added a paragraph to a page.
- Action "new item" by polling: read the database sorted by `created_time`, with an `on_or_after` filter.
- Read a page that is not shared with the connection.
- Refreshed the token, then reused an old refresh token.

All calls use the header `Notion-Version: 2025-09-03`.

## Results

| Check | Result |
| --- | --- |
| Code exchange | 200, 0.84 s. Gives an access token and a refresh token, no expiry field |
| Create a database | 200, 0.72 s |
| Create a page (3 times) | 200, 0.44 to 0.50 s |
| Append a paragraph | 200, 0.64 s |
| Query the database | 200, 0.40 s |
| Page not shared | 404 `object_not_found`: "Make sure the relevant pages and databases are shared" |
| Refresh | 200. New access token and new refresh token |
| Old access token after a refresh | 401 `unauthorized` |
| Reuse an old refresh token | 200. Then the newest tokens stop working (401, then 400 `invalid_grant`) |

## Notes

- **`created_time` has a precision of one minute.** The 3 pages had the same `created_time`.
  A polling cursor on the time alone misses or repeats items. The hook must use `on_or_after` on the last time,
  and keep the IDs of the pages already seen for that minute. The page ID is the key that stops duplicates.
- **A refresh kills the old access token at once.** A worker that still uses it gets 401.
- **Two refreshes at the same time break the connection.** The second refresh wins and the first tokens die.
  If a worker loses the newest tokens, the user must connect again. The server must allow one refresh at a time
  per connection (for example a row lock in PostgreSQL), and save the new tokens before the next call.
- The token response contains the name and the email of the Notion user. Store only what the product needs
  (SEC-GDPR). Notion OAuth is not OIDC: do not use it to sign in.
- The user chooses the shared pages. The web client must explain the 404 when a page is not shared.
- A simple table in a page is not a database. The API cannot query it. The action needs a real database.
- Not tested: webhooks. They need a public HTTPS URL, set once per connection in the Notion dashboard.
  The documentation gives an event `id` (key against duplicates) and an `X-Notion-Signature` header (HMAC-SHA256)
  to check. Until we have a public URL, polling is the way to detect events.
- Not tested: rate limits (documentation: 180 requests per minute per connection, 429 with `Retry-After`).

## Repeat

1. In https://app.notion.com/developers/connections, create an OAuth connection.
   Add the redirect URI `http://localhost:8080/callback`.
2. Open the authorization URL in a browser and share one page:

   ```text
   https://api.notion.com/v1/oauth/authorize?client_id=<CLIENT_ID>&response_type=code&owner=user&redirect_uri=http%3A%2F%2Flocalhost%3A8080%2Fcallback&state=<RANDOM>
   ```

3. Copy the `code` from the address bar, then get the tokens:

   ```sh
   curl -s -u "$CLIENT_ID:$CLIENT_SECRET" https://api.notion.com/v1/oauth/token \
     -H "Content-Type: application/json" -H "Notion-Version: 2025-09-03" \
     -d '{"grant_type":"authorization_code","code":"<CODE>","redirect_uri":"http://localhost:8080/callback"}'
   ```

4. Create a page in a database (`$DS` is the data source ID of the database):

   ```sh
   curl -s https://api.notion.com/v1/pages -H "Authorization: Bearer $TOKEN" \
     -H "Content-Type: application/json" -H "Notion-Version: 2025-09-03" \
     -d '{"parent":{"type":"data_source_id","data_source_id":"'"$DS"'"},"properties":{"Name":{"title":[{"text":{"content":"Weekly report"}}]}}}'
   ```

5. Read the new items, oldest first:

   ```sh
   curl -s https://api.notion.com/v1/data_sources/$DS/query -H "Authorization: Bearer $TOKEN" \
     -H "Content-Type: application/json" -H "Notion-Version: 2025-09-03" \
     -d '{"filter":{"timestamp":"created_time","created_time":{"on_or_after":"<LAST_TIME>"}},"sorts":[{"timestamp":"created_time","direction":"ascending"}]}'
   ```

Do not put the client secret or the tokens in the repository.

## Sources

- Authorization: https://developers.notion.com/docs/authorization
- Refresh a token: https://developers.notion.com/reference/refresh-a-token
- Create a page: https://developers.notion.com/reference/post-page
- Append block children: https://developers.notion.com/reference/patch-block-children
- Query a data source: https://developers.notion.com/reference/query-a-data-source
- Webhooks: https://developers.notion.com/reference/webhooks
- Event types and delivery: https://developers.notion.com/reference/webhooks-events-delivery
- Request limits: https://developers.notion.com/reference/request-limits
- Upgrade guide 2025-09-03: https://developers.notion.com/docs/upgrade-guide-2025-09-03
