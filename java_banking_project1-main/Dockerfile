FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY src ./src
COPY lib ./lib

RUN javac -cp "lib/*" -d out src/Bank/*.java

CMD ["java", "-cp", "out:lib/*", "Bank.BankHttpServer"]
