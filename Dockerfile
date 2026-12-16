
FROM eclipse-temurin:17-jre

ENV JAVA_HOME=/opt/java/openjdk
ENV HBASE_HOME=/opt/hbase
ENV PATH="${JAVA_HOME}/bin:${HBASE_HOME}/bin:${PATH}"

COPY hbase-2.6.7 /opt/hbase

WORKDIR /opt/hbase

EXPOSE 16000 16010 16020 16030 2181

CMD ["bin/hbase", "master", "start"]
