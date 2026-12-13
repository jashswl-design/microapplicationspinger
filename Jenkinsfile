pipeline {
    agent {
        label 'docker-agent'
    }

    environment {
        AWS_REGION = 'ap-south-1'
        ECR_REPO   = 'microapplicationspinger'
        BUILD_TAG  = "1.${env.BUILD_NUMBER}"
    }

    stages {
        stage('1. Checkout & Verify AWS IAM Role') {
            steps {
                sh '''
                    rm -f .deploy_started
                    aws --version
                    aws sts get-caller-identity
                '''
            }
        }

        stage('2. Login to Private AWS ECR') {
            steps {
                sh 'make ecr-login'
            }
        }

        stage('3. Build 6 Tomcat Images') {
            steps {
                sh "make build TAG=${BUILD_TAG}"
            }
        }

        stage('4. Push 6 Images to AWS ECR') {
            steps {
                sh "make push TAG=${BUILD_TAG}"
            }
        }

        stage('5. Deploy from AWS ECR (Ports 9090-9095)') {
            steps {
                sh """
                    touch .deploy_started
                    make up TAG=${BUILD_TAG}
                """
            }
        }

        stage('6. BVT / Sanity Test with curl') {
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
        success {
            sh """
                echo "${BUILD_TAG}" > /home/ubuntu/.pinger_last_good_tag
                rm -f .deploy_started
            """
            echo "SUCCESS: Build ${BUILD_TAG} passed BVT and is saved as last-known-good in AWS ECR!"
        }
        failure {
            sh '''
                if [ -f .deploy_started ] && [ -f /home/ubuntu/.pinger_last_good_tag ]; then
                    LAST_GOOD=$(cat /home/ubuntu/.pinger_last_good_tag)
                    echo "!!! RUNTIME BVT FAILED - AUTO-ROLLING BACK FROM AWS ECR TO TAG: ${LAST_GOOD} !!!"
                    make ecr-login
                    make up TAG=${LAST_GOOD}
                    make test
                    echo "ROLLBACK COMPLETE: Production restored to verified ECR tag ${LAST_GOOD}."
                else
                    echo "BUILD FAILED BEFORE DEPLOY: Existing production containers were NOT touched!"
                fi
                rm -f .deploy_started
            '''
        }
        always {
            sh 'make status'
        }
    }
}