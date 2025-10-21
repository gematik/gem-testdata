@Library('gematik-jenkins-shared-library') _
// GitHub
def REPO_URL = 'https://github.com/gematik/gem-testdata.git'
def BRANCH = 'main'
def POM_PATH = 'pom.xml'

pipeline {

    options {
        disableConcurrentBuilds()
        skipDefaultCheckout()
        buildDiscarder logRotator(artifactDaysToKeepStr: '', artifactNumToKeepStr: '', daysToKeepStr: '', numToKeepStr: '5')
    }

    agent { label 'k8-publish' }

    tools {
        maven 'Default'
    }
    stages {

        stage('Initialize') {
            steps {
                useJdk('OPENJDK17')
            }
        }

        stage('Checkout') {
            steps {
                git branch: BRANCH,
                        url: REPO_URL
            }
        }

        stage('Build') {
            steps {
                mavenBuild()
                archiveArtifacts allowEmptyArchive: true, artifacts: '**/target/*.jar,**/target/*.war', fingerprint: true
            }
        }

        // change the stage if you need other testing before you publish
        stage('Unit Test') {
            steps {
                mavenVerify()
            }
        }

       stage('Publish to MavenCentral') {
            steps {
                mavenDeploy(POM_PATH, "-Pexternal")
            }
        }
    }
}
