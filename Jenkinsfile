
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

       stage('Kubernetes Access Check') {
    steps {
        bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl config current-context'
        bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl get nodes'
    }
}
    }

    post {
        success {
            echo 'Kubernetes Access Check Completed!'
        }
        failure {
            echo 'Pipeline Failed!'
        }
    }
}
