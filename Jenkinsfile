
pipeline {
    agent any

    stages {

        stage('Checkout') {
            steps {
                git branch: 'main',
                url: 'https://github.com/bhavithanarala2009-glitch/FixMyCampus.git'
            }
        }

        stage('Maven Build') {
            steps {
                bat 'mvn clean package -DskipTests'
            }
        }

        stage('Docker Build') {
            steps {
                bat 'docker build -t fixmycampus .'
            }
        }

        stage('Docker Deploy') {
            steps {
                bat '''
                docker rm -f fixmycampus-container 2>NUL
                docker run -d -p 8081:8081 --name fixmycampus-container fixmycampus
                '''
            }
        }
    }

    post {
        success {
            echo 'FixMyCampus Pipeline Completed Successfully!'
        }

        failure {
            echo 'FixMyCampus Pipeline Failed!'
        }
    }
}
