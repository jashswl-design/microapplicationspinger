pipeline {
    agent {
        label 'docker-agent'
    }

    environment {
        BUILD_TAG = "1.${env.BUILD_NUMBER}"
    }

    stages {
        stage('1. Checkout Code') {
            steps {
                echo "Building MicroApplicationsPinger tag ${BUILD_TAG} on agent ${env.NODE_NAME}"
                sh 'ls -lrt'
            }
        }

        stage('2. Build 6 Tomcat Docker Images') {
            steps {
                sh "make build TAG=${BUILD_TAG}"
                sh 'docker images | grep micro-app-'
            }
        }

        stage('3. Deploy Containers on microapp-net (9090-9095)') {
            steps {
                sh "make up TAG=${BUILD_TAG}"
            }
        }

        stage('4. BVT / Sanity Test with curl') {
            options {
                retry(3)
            }
            steps {
                sh 'make test'
                sh 'make tomcat-check'
            }
        }
    }

    post {
        always {
            sh 'make status'
        }
        success {
            echo "SUCCESS: MicroApplicationsPinger build #${env.BUILD_NUMBER} (${BUILD_TAG}) is LIVE on ports 9090-9095!"
        }
        failure {
            echo "FAILED: Check Console Output at ${env.BUILD_URL}console"
        }
    }
}