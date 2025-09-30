/*
 * Copyright 2025 gematik GmbH
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@Library('gematik-jenkins-shared-library') _

def CREDENTIAL_ID_GEMATIK_GIT = 'svc_gitlab_prod_credentials'
def REPO_URL = createGitUrl('tiger/gem-testdata')
def BRANCH = 'main'
def TITLE_TEXT = 'Release'
def GROUP_ID_PATH = "de/gematik/test"
def GROUP_ID = "de.gematik.test"
def JIRA_PROJECT_ID = 'TES'
def GITLAB_PROJECT_ID = '1660'
def POM_PATH = 'pom.xml'
def PACKAGING = "jar"

pipeline {
    options {
        disableConcurrentBuilds()
        buildDiscarder logRotator(artifactDaysToKeepStr: '', artifactNumToKeepStr: '', daysToKeepStr: '', numToKeepStr: '5')
    }

    agent { label 'k8-backend-small' }

    tools {
        maven 'Default'
    }
    environment {
        JAVA_TOOL_OPTIONS = '-Xmx16g  -Xms1g -Dgwt.extraJvmArgs="-Xmx16g -Xms1g"'
        TAGNAME = "v${RELEASE_VERSION}"
    }

    parameters {
        string(name: 'NEW_VERSION', defaultValue: '', description: 'Bitte die nächste Version für das Projekt eingeben, format [0-9]+.[0-9]+.[0-9]+ \nHinweis: Version 0.0.[0-9] ist keine gültige Version!')
    }

    stages {
        stage('Initialise') {
            steps {
                checkVersion(NEW_VERSION) // Eingabe erfolgt über Benutzerinteraktion beim Start des Jobs
                gitSetIdentity()
                useJdk('OPENJDK17')
            }
        }

        stage('Checkout') {
            steps {
                git branch: BRANCH, credentialsId: CREDENTIAL_ID_GEMATIK_GIT,
                        url: REPO_URL
            }
        }

        stage('set Version') {
            steps {
                mavenSetVersion(RELEASE_VERSION, POM_PATH)
            }
        }

        stage('Build') {
            steps {
                mavenBuild(POM_PATH)
            }
        }

        stage('Test') {
            steps {
                mavenTest(POM_PATH, "", false)
            }
        }

        stage('deploy') {
            steps {
                mavenDeploy(POM_PATH)
            }
        }

        stage('Create Release-Tag') {
            steps {
                gitCreateAndPushTag(JIRA_PROJECT_ID, TAGNAME, BRANCH)
            }
        }

        stage('Create GitLab Release') {
            steps {
                gitLabCreateMavenRelease(JIRA_PROJECT_ID, GITLAB_PROJECT_ID, TITLE_TEXT, RELEASE_VERSION, TAGNAME, POM_PATH)
            }
        }

        stage('Release Jira-Version') {
            steps {
                jiraReleaseProjectVersion(JIRA_PROJECT_ID, RELEASE_VERSION)
            }
        }

        stage('Create New Jira-Version') {
            steps {
                jiraCreateNewVersion(JIRA_PROJECT_ID, NEW_VERSION)
            }
        }

        stage('prepare external release') {
            steps{
                mavenSetVersion(RELEASE_VERSION, POM_PATH)
                gitCommitAndTag("gem-testdata: RELEASE R${RELEASE_VERSION}","R${RELEASE_VERSION}", "", "", true, false)
            }
        }

        stage('UpdateProject with new Version') {
            steps {
                mavenSetVersion("${NEW_VERSION}-SNAPSHOT", POM_PATH)
                gitPushVersionUpdate(JIRA_PROJECT_ID, "${NEW_VERSION}-SNAPSHOT", BRANCH)
            }
        }
    }
}
