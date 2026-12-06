FROM eclipse-temurin:21.0.5_11-jdk-alpine
WORKDIR /app
COPY src ./src
COPY tests ./tests
RUN mkdir -p out && javac -d out src/com/yubi/pricing/model/*.java src/com/yubi/pricing/convention/*.java src/com/yubi/pricing/engine/*.java src/com/yubi/pricing/Main.java tests/com/yubi/pricing/InvariantTestSuite.java
CMD ["sh", "-c", "java -cp out com.yubi.pricing.InvariantTestSuite && java -cp out com.yubi/pricing/Main --server"]
