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

## Security

Go's standard library provides HTTP and TLS building blocks, but no ready-made
authentication, authorization, or CSRF policy. These would need to be added deliberately
as middleware or handlers. This is a lightweight choice, but it leaves more
security decisions to the application.
