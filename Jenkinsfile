pipeline {
    agent { label 'built-in' }

    options {
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
    }

    parameters {
        string(name: 'DB_CREDENTIAL_ID', defaultValue: 'autoloc-ci-postgres-password', description: 'Identifiant Jenkins Credentials de type Secret text pour PostgreSQL CI.')
    }

    environment {
        PATH = "${env.NODE24_HOME};${env.PATH}"
        FRONTEND_PORT = '24200'
        BACKEND_PORT = '28081'
        AUTOLOC_TEST_POSTGRES = 'false'
        AUTOLOC_URL = 'http://localhost:24200'
        AUTOLOC_COMPOSE_STARTED = 'false'
    }

    stages {
        stage('Checkout GitLab') {
            steps {
                checkout scm
                script {
                    env.COMPOSE_PROJECT_NAME = "autoloc-ci-${env.JOB_NAME.hashCode().toString().replace('-', 'n')}-${env.BUILD_NUMBER}"
                }
            }
        }

        stage('Prérequis Windows') {
            steps {
                powershell '''
                    $ErrorActionPreference = 'Stop'
                    foreach ($dossier in 'backend/target/surefire-reports',
                                         'tests-e2e/target/surefire-reports',
                                         'frontend/test-results') {
                        Get-ChildItem -LiteralPath $dossier -Filter '*.xml' -ErrorAction SilentlyContinue |
                            Remove-Item
                    }
                    if (-not $env:NODE24_HOME -or
                        -not (Test-Path -LiteralPath "$env:NODE24_HOME/node.exe") -or
                        -not (Test-Path -LiteralPath "$env:NODE24_HOME/npm.cmd")) {
                        throw 'NODE24_HOME doit désigner le dossier contenant Node.js 24 et npm.'
                    }
                    $nodeVersion = & node -p "process.versions.node"
                    if ($LASTEXITCODE -ne 0 -or $nodeVersion -notmatch '^24\\.') {
                        throw 'Node.js 24 requis. Renseigner NODE24_HOME ou corriger PATH.'
                    }
                    node --version
                    $npmVersion = & npm.cmd --version
                    if ($LASTEXITCODE -ne 0 -or $npmVersion -notmatch '^11\\.') {
                        throw 'npm 11 requis dans NODE24_HOME.'
                    }
                    $npmVersion
                    where.exe node
                    where.exe npm.cmd
                    $maven = & mvn.cmd -version
                    if ($LASTEXITCODE -ne 0) { throw 'Maven indisponible.' }
                    $maven
                    if (($maven -join ' ') -notmatch 'Java version: 21[.,]') {
                        throw 'Maven doit utiliser Java 21 via JAVA_HOME.'
                    }
                    git --version
                    docker compose version
                    if ($LASTEXITCODE -ne 0) { throw 'Docker Compose indisponible.' }
                    $moteur = & docker info --format '{{.OSType}}'
                    if ($LASTEXITCODE -ne 0 -or $moteur -ne 'linux') {
                        throw 'Docker Desktop Linux inaccessible au compte Jenkins.'
                    }
                    foreach ($port in 24200, 28081) {
                        if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
                            throw "Le port CI $port est occupé."
                        }
                    }
                    foreach ($rapport in 'frontend/test-results/junit.xml') {
                        if (Test-Path -LiteralPath $rapport) { Remove-Item -LiteralPath $rapport }
                    }
                    Get-ChildItem -LiteralPath 'tests-e2e/target/screenshots' -Filter '*.png' -ErrorAction SilentlyContinue |
                        Remove-Item
                '''
            }
        }

        stage('Tests backend') {
            steps {
                bat 'mvn.cmd -B -ntp -f backend/pom.xml clean test'
            }
        }

        stage('Tests frontend') {
            steps {
                dir('frontend') {
                    bat 'npm.cmd ci'
                    bat 'npm.cmd test'
                }
            }
        }

        stage('Build applications') {
            steps {
                bat 'mvn.cmd -B -ntp -f backend/pom.xml -DskipTests package'
                dir('frontend') {
                    bat 'npm.cmd run build'
                }
                bat 'mvn.cmd -B -ntp -f tests-e2e/pom.xml clean'
            }
        }

        stage('Docker Build et démarrage CI') {
            steps {
                withCredentials([string(credentialsId: params.DB_CREDENTIAL_ID, variable: 'POSTGRES_PASSWORD')]) {
                    powershell '''
                        $ErrorActionPreference = 'Stop'
                        docker compose --env-file .env.example config --quiet
                        if ($LASTEXITCODE -ne 0) { throw 'Configuration Compose invalide.' }
                        docker compose --env-file .env.example build
                        if ($LASTEXITCODE -ne 0) { throw 'Construction Docker en échec.' }
                    '''
                    script { env.AUTOLOC_COMPOSE_STARTED = 'true' }
                    powershell '''
                        docker compose --env-file .env.example up -d --no-build
                        if ($LASTEXITCODE -ne 0) { throw 'Démarrage Compose en échec.' }
                    '''
                }
            }
        }

        stage('Seed et disponibilité CI') {
            steps {
                withCredentials([string(credentialsId: params.DB_CREDENTIAL_ID, variable: 'POSTGRES_PASSWORD')]) {
                    powershell '''
                        $ErrorActionPreference = 'Stop'
                        Get-Content -Raw -Encoding UTF8 db/seed.sql |
                            docker compose --env-file .env.example exec -T db psql -X -v ON_ERROR_STOP=1 -U autoloc -d autoloc
                        if ($LASTEXITCODE -ne 0) { throw 'Initialisation du catalogue CI en échec.' }
                        $pret = $false
                        for ($essai = 0; $essai -lt 60; $essai++) {
                            try {
                                $page = Invoke-WebRequest "$env:AUTOLOC_URL/" -UseBasicParsing -TimeoutSec 5
                                $vehicules = Invoke-RestMethod "$env:AUTOLOC_URL/api/vehicules" -TimeoutSec 5
                                if ($page.StatusCode -eq 200 -and $vehicules.Count -eq 6) {
                                    $pret = $true
                                    break
                                }
                            } catch { }
                            Start-Sleep -Seconds 2
                        }
                        if (-not $pret) { throw 'Frontend et catalogue CI non prêts.' }
                        docker compose --env-file .env.example ps
                    '''
                }
            }
        }

        stage('Tests Selenium') {
            steps {
                bat 'mvn.cmd -B -ntp -f tests-e2e/pom.xml "-Dautoloc.url=%AUTOLOC_URL%" -Dautoloc.headless=true test'
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/TEST-*.xml,frontend/test-results/junit.xml,tests-e2e/target/surefire-reports/TEST-*.xml'
            archiveArtifacts allowEmptyArchive: true, artifacts: 'tests-e2e/target/screenshots/*.png'
        }
        cleanup {
            script {
                if (env.AUTOLOC_COMPOSE_STARTED == 'true') {
                    withCredentials([string(credentialsId: params.DB_CREDENTIAL_ID, variable: 'POSTGRES_PASSWORD')]) {
                        powershell '''
                            docker compose --env-file .env.example logs --no-color --tail 60
                            docker compose --env-file .env.example down --remove-orphans
                            if ($LASTEXITCODE -ne 0) { throw 'Nettoyage Compose CI en échec.' }
                        '''
                    }
                }
            }
        }
    }
}
