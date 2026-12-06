FROM eclipse-temurin:21-jdk-jammy@sha256:d8f38a1b0dd10ea48bfdd161614157d29ef6154ca86371446dcd54cadcda8faf
WORKDIR /project
COPY manifest.mf .
COPY lib/postgresql-42.7.15.jar ./lib/
COPY src ./src
COPY test ./test
RUN mkdir -p out checks \
    && javac -encoding UTF-8 --release 21 -d out src/sim/*.java \
    && jar --create --file simulator.jar --manifest manifest.mf -C out . \
    && javac -encoding UTF-8 --release 21 -cp out -d checks test/sim/*.java
CMD ["java", "-Djava.awt.headless=true", "-cp", "out:checks:lib/*", "sim.Checks"]