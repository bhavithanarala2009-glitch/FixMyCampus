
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
                bat 'docker build -t fixmycampus:latest .'
            }
        }

        stage('Kubernetes Access Check') {
            steps {
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl config current-context'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl get nodes'
            }
        }

        stage('Deploy to Kubernetes') {
            steps {
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl apply -f k8s\\deployment.yaml'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl apply -f k8s\\service.yaml'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl rollout restart deployment/fixmycampus-deployment'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl rollout status deployment/fixmycampus-deployment --timeout=180s'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl get pods'
                bat 'set KUBECONFIG=C:\\Users\\kumar\\.kube\\config && kubectl get services'
            }
        }
    }

    post {
        success {
            echo 'FixMyCampus deployed successfully to Kubernetes!'
        }

        failure {
            echo 'Pipeline Failed!'
        }
    }
}
