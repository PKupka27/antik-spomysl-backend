#!/bin/bash

echo "Pulling latest code from Git..."
git pull origin new_from_release_security || { echo "Git pull failed"; exit 1; }

echo "Building the project with Maven..."
mvn clean install -Dspring.profiles.active=admin -DskipTests || { echo "Maven build failed"; exit 1; }

echo "Stopping any existing Java process..."
pkill -f 'java -jar' || echo "No Java process running"

echo "Starting application..."
nohup java -jar spomysl-0.0.1-SNAPSHOT.jar --server.port=8080 --server.address=0.0.0.0 > app.log 2>&1 &

echo "Deployment complete."
