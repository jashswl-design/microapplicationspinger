#!/bin/bash
# Pulls and deploys 5 Tomcat micro apps (9091-9095) + Status Dashboard (9090)
# directly from AWS ECR onto the custom bridge network 'microapp-net'

if [ $# -ne 2 ]
then
    echo "Usage: ./scripts/deploy.sh <ECR_REPO_URI> <TAG>"
    exit 1
fi

ECR_REPO_URI=$1
TAG=$2
NETWORK_NAME="microapp-net"

# 1. Ensure custom Docker bridge network exists
docker network inspect $NETWORK_NAME > /dev/null 2>&1
if [ $? -ne 0 ]
then
    echo "Creating custom bridge network: $NETWORK_NAME"
    docker network create $NETWORK_NAME
fi

# 2. Pull from AWS ECR and start service1 through service5 (ports 9091-9095)
for i in 1 2 3 4 5
do
    PORT=`expr 9090 + $i`
    CONTAINER="service$i"
    IMAGE="${ECR_REPO_URI}:service${i}-${TAG}"

    echo "Pulling $IMAGE from AWS ECR..."
    docker pull $IMAGE || exit 1

    docker rm -f $CONTAINER > /dev/null 2>&1
    docker run -d \
        --name $CONTAINER \
        --network $NETWORK_NAME \
        -p $PORT:8080 \
        $IMAGE > /dev/null

    if [ $? -eq 0 ]
    then
        echo "SUCCESS: $CONTAINER deployed from ECR -> http://localhost:$PORT"
    else
        echo "ERROR: Failed to start $CONTAINER"
        exit 1
    fi
done

# 3. Pull from AWS ECR and start status-monitor (port 9090)
STATUS_IMAGE="${ECR_REPO_URI}:status-${TAG}"
echo "Pulling $STATUS_IMAGE from AWS ECR..."
docker pull $STATUS_IMAGE || exit 1

docker rm -f status-monitor > /dev/null 2>&1
docker run -d \
    --name status-monitor \
    --network $NETWORK_NAME \
    -p 9090:8080 \
    $STATUS_IMAGE > /dev/null

if [ $? -eq 0 ]
then
    echo "SUCCESS: status-monitor deployed from ECR -> http://localhost:9090/status"
else
    echo "ERROR: Failed to start status-monitor"
    exit 1
fi

echo "Waiting 6 seconds for Apache Tomcat to unpack ROOT.war..."
sleep 6
docker ps --format "table {{.Names}}\t{{.Image}}\t{{.Status}}"