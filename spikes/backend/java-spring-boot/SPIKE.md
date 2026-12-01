Easy to setup using IntelliJ Idea
On the bell, stuck at importing required package in the java file, but it should work as expected. Turns out I was just missing a dependency package.
Choosing the framework was the longest
It is very well documented with lots of features
Very fast to create the ping endpoint.

Adding connection to a DB was very easy, just had to add the dependency and configure the application.properties file.
Also, IntelliJ Idea has a great plugin for Spring Boot that makes it really easy to generate the Entity from an existing db.
Adding the method was also easy, using the jpaRepository with already existing methods on accessing the Entity.

## Security

Spring Security is an optional dependency, so authentication and authorization
must be explicitly added and configured. Once added, its standard CSRF protection
is a useful default for browser-based sessions. Spring Data JPA also provides
parameterized access patterns that help avoid SQL injection when used instead of
building query strings. The extra dependency and configuration are justified
by the framework's established security features, but they are not automatic merely
because the application uses Spring Boot.
