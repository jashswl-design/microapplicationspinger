#!/bin/bash
# Deploys 5 Tomcat micro applications (ports 9091-9095) and Status Dashboard (port 9090)
# onto the custom Docker bridge network 'microapp-net'

TAG="1.0"
NETWORK_NAME="microapp-net"

# Optional runtime argument ($1) lets Jenkins pass a build version tag (e.g., 1.5)
if [ $# -eq 1 ]
then
    TAG=$1
fi

# 1. Create custom Docker bridge network if it does not exist
docker network inspect $NETWORK_NAME > /dev/null 2>&1
if [ $? -ne 0 ]
then
    echo "Creating custom bridge network: $NETWORK_NAME"
    docker network create $NETWORK_NAME
else
    echo "Bridge network $NETWORK_NAME already exists."
fi

# 2. Deploy service1 through service5 on ports 9091-9095
for i in 1 2 3 4 5
do
    PORT=`expr 9090 + $i`
    CONTAINER="service$i"
    IMAGE="micro-app-service$i:$TAG"

    echo "Deploying $CONTAINER ($IMAGE) on host port $PORT..."
    docker rm -f $CONTAINER > /dev/null 2>&1

    docker run -d \
        --name $CONTAINER \
        --network $NETWORK_NAME \
        -p $PORT:8080 \
        $IMAGE > /dev/null

    if [ $? -eq 0 ]
    then
        echo "SUCCESS: $CONTAINER is running -> http://localhost:$PORT"
    else
        echo "ERROR: Failed to start $CONTAINER"
        exit 1
    fi
done

# 3. Deploy Container Status Dashboard on port 9090
echo "Deploying status-monitor (micro-app-status:$TAG) on host port 9090..."
docker rm -f status-monitor > /dev/null 2>&1

docker run -d \
    --name status-monitor \
    --network $NETWORK_NAME \
    -p 9090:8080 \
    micro-app-status:$TAG > /dev/null

if [ $? -eq 0 ]
then
    echo "SUCCESS: status-monitor is running -> http://localhost:9090/status"
else
    echo "ERROR: Failed to start status-monitor"
    exit 1
fi

echo "Waiting 6 seconds for Apache Tomcat to unpack ROOT.war..."
sleep 6
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"