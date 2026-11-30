# Laravel

*Immediately write spikes/<technology>/SPIKE.md recording, at minimum: where
you were when time ran out, what consumed the most minutes, and what you would need to go further.*

-> When the time ran out I had finished launching the server.
-> Update the .env file, looking for the right variable to change
-> More tutorial linked directly to the documentation

## Security

Laravel provides useful web defaults such as CSRF protection for web routes,
request validation, and password hashing help. These reduce the amount of 
security to write, but routes still need authentication and authorization rules.
The `.env` file is the right place for local secrets, and must not be exposed in
production.
