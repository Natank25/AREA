where you were when time ran out?:
_ had the main.go file & templates/index.html (copied from stackoverflow from lack of time).
(https://stackoverflow.com/questions/49921937/setting-up-a-web-server-using-go)
_ had launched server & had a page at http://localhost:8080/

what consumed the most minutes?:
_ spent 10 minutes choosing the stack of the group (1/3 of the time)
_ spent most of my time installing golang & trying to resolve a problem in my vscode editor
(vscode kept deleting my go code) (~3/6 of the time)
_ spent the rest coding (~1/6 of the time)

what you would need to go further?:
_ clear example of the go use with a server & how to ping (video)
_ clearer way to install go
_ resolve my issue with vscode deleting go code

On second spike, added connection to database.
Raw SQL isn't the best way to interact with a database. It's better to use an ORM (Object-Relational Mapping) directly.

Go doesn't support automatic caching or database optimization like batched commits or other.
Finding the doc was relativly easy for Gin and for the Postgres driver.

What I used is the official tutorial for Gin (https://go.dev/doc/tutorial/web-service-gin)

The overall code structure is simple and easy to understand. It uses the Gin framework for routing and the database/sql package for interacting with the PostgreSQL database.
