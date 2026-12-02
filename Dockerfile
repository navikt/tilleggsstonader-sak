FROM europe-north1-docker.pkg.dev/cgr-nav/pull-through/nav.no/jre:openjdk-25@sha256:37b7ef9a7677d2478ab9df48ee8ae5da151d0f63adee3ccd1c1bf24eafe68af4

COPY --chown=1069:1069 build/libs/app.jar /app.jar

EXPOSE 8080

CMD ["-jar", "/app.jar"]
