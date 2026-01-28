#!/bin/bash
echo "Compiling Java backend..."
/usr/bin/mvn -f ia_assistant/java_backend/pom.xml clean package
