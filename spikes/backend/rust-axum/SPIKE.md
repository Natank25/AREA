Took a long time to find a good library for Rust and Axum to operate the DB.
Finally chose sea-orm because it is an orm that is compatible with Axum and thus it is easy to use.
The documentation is not very good, it is not very clear and the "Getting Started" just redirects to the index.

When time ran out i only had created an entity using the sea-orm-cli and a small web server that doesn't do anything much.

## Security

Axum is intentionally modular and does not provide authentication or CSRF
protection by itself, these need to be selected and wired through
middleware. SeaORM's query APIs can use bound values rather than SQL string
concatenation, which helps prevent SQL injection. Choosing Axum and SeaORM gives a
typed, composable stack, but the team must own the security configuration and keep its
dependencies current.
