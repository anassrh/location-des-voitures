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
    }

    stages {
        stage('Checkout GitLab') {
            steps {
                script {
                    env.AUTOLOC_COMPOSE_STARTED = 'false'
                    env.AUTOLOC_PUBLISHED_COMMIT = ''
                    env.AUTOLOC_CI_PROJECT = "autoloc-ci-${env.JOB_NAME.hashCode().toString().replace('-', 'n')}-${env.BUILD_NUMBER}"
                    env.COMPOSE_PROJECT_NAME = env.AUTOLOC_CI_PROJECT
                    def revision = checkout scm
                    env.AUTOLOC_TESTED_COMMIT = revision.GIT_COMMIT
                    env.AUTOLOC_CHECKOUT_BRANCH = revision.GIT_BRANCH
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
                        docker compose --env-file .env.example -f docker-compose.yml -p $env:AUTOLOC_CI_PROJECT up -d --no-build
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

        stage('Docker Push') {
            when {
                expression {
                    !env.CHANGE_ID &&
                    (!env.BRANCH_NAME || env.BRANCH_NAME == 'main') &&
                    env.AUTOLOC_CHECKOUT_BRANCH in ['main', 'origin/main', 'refs/heads/main', 'refs/remotes/origin/main']
                }
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'autoloc-gitlab-registry',
                        usernameVariable: 'REGISTRY_USERNAME', passwordVariable: 'REGISTRY_TOKEN')]) {
                    powershell '''
                        $ErrorActionPreference = 'Stop'
                        $commit = & git rev-parse HEAD
                        if ($LASTEXITCODE -ne 0 -or $commit -notmatch '^[0-9a-f]{40}$' -or
                            $commit -ne $env:AUTOLOC_TESTED_COMMIT) {
                            throw 'Le commit courant ne correspond pas au checkout testé.'
                        }
                        $main = & git rev-parse refs/remotes/origin/main
                        if ($LASTEXITCODE -ne 0 -or $main -ne $commit) {
                            throw 'La publication exige le commit de origin/main.'
                        }

                        # Récupérer les images exactes des conteneurs qui ont passé Selenium.
                        $images = @{}
                        foreach ($service in 'backend', 'frontend') {
                            $conteneurs = @(& docker ps -q --filter "label=com.docker.compose.project=$env:COMPOSE_PROJECT_NAME" --filter "label=com.docker.compose.service=$service")
                            if ($LASTEXITCODE -ne 0 -or $conteneurs.Count -ne 1) {
                                throw "Conteneur CI unique introuvable pour $service."
                            }
                            $image = & docker inspect --format '{{.Image}}' $conteneurs[0]
                            if ($LASTEXITCODE -ne 0) { throw "Image CI introuvable pour $service." }
                            $images[$service] = $image
                        }
                        $endpoint = & docker context inspect --format '{{.Endpoints.docker.Host}}'
                        if ($LASTEXITCODE -ne 0 -or -not $endpoint) { throw 'Moteur Docker introuvable.' }
                        $configuration = Join-Path ([System.IO.Path]::GetTempPath()) ('autoloc-registry-' + [guid]::NewGuid())
                        New-Item -ItemType Directory -Path $configuration | Out-Null
                        try {
                            Write-Host 'Registre ciblé : registry.gitlab.com'
                            $usernamePresent = -not [string]::IsNullOrEmpty($env:REGISTRY_USERNAME)
                            $tokenPresent = -not [string]::IsNullOrEmpty($env:REGISTRY_TOKEN)
                            Write-Host "REGISTRY_USERNAME présente : $usernamePresent"
                            Write-Host "REGISTRY_TOKEN présente : $tokenPresent"
                            if (-not $usernamePresent -or -not $tokenPresent) {
                                throw 'Credential du registre incomplet.'
                            }
                            if ($env:REGISTRY_USERNAME -match '["\\r\\n]') {
                                throw 'Username du registre invalide.'
                            }
                            $encodageInitial = [Console]::InputEncoding
                            try {
                                [Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
                                $demarrage = New-Object System.Diagnostics.ProcessStartInfo
                                $demarrage.FileName = (Get-Command docker.exe -ErrorAction Stop).Source
                                $demarrage.Arguments = '--config "{0}" --host "{1}" login registry.gitlab.com --username "{2}" --password-stdin' -f $configuration, $endpoint, $env:REGISTRY_USERNAME
                                $demarrage.UseShellExecute = $false
                                $demarrage.CreateNoWindow = $true
                                $demarrage.RedirectStandardInput = $true
                                $demarrage.RedirectStandardOutput = $true
                                $demarrage.RedirectStandardError = $true
                                $processus = New-Object System.Diagnostics.Process
                                $processus.StartInfo = $demarrage
                                try {
                                    if (-not $processus.Start()) { throw 'Démarrage de docker login impossible.' }
                                    $sortie = $processus.StandardOutput.ReadToEndAsync()
                                    $erreur = $processus.StandardError.ReadToEndAsync()
                                    # Écriture UTF-8 directe, sans BOM, conversion du pipeline ni ajout de fin de ligne.
                                    $octets = [System.Text.Encoding]::UTF8.GetBytes($env:REGISTRY_TOKEN)
                                    $processus.StandardInput.BaseStream.Write($octets, 0, $octets.Length)
                                    $processus.StandardInput.Close()
                                    $processus.WaitForExit()
                                    $null = $sortie.GetAwaiter().GetResult()
                                    $null = $erreur.GetAwaiter().GetResult()
                                    Write-Host "Code de retour de docker login : $($processus.ExitCode)"
                                    if ($processus.ExitCode -ne 0) { throw 'Authentification au registre en échec.' }
                                } finally {
                                    $processus.Dispose()
                                }
                            } finally {
                                [Console]::InputEncoding = $encodageInitial
                            }
                            foreach ($service in 'backend', 'frontend') {
                                $destination = "registry.gitlab.com/anasrhouzladi86/location-voitures/${service}:$commit"
                                docker --config $configuration --host $endpoint tag $images[$service] $destination
                                if ($LASTEXITCODE -ne 0) { throw "Création du tag en échec pour $service." }
                                docker --config $configuration --host $endpoint push $destination
                                if ($LASTEXITCODE -ne 0) { throw "Publication en échec pour $service." }
                            }
                        } finally {
                            try {
                                docker --config $configuration --host $endpoint logout registry.gitlab.com
                                if ($LASTEXITCODE -ne 0) { throw 'Déconnexion du registre en échec.' }
                            } finally {
                                $fichier = Join-Path $configuration 'config.json'
                                if (Test-Path -LiteralPath $fichier) { Remove-Item -LiteralPath $fichier }
                                Remove-Item -LiteralPath $configuration
                            }
                        }
                    '''
                }
                script { env.AUTOLOC_PUBLISHED_COMMIT = env.AUTOLOC_TESTED_COMMIT }
            }
        }

        stage('Docker Deploy') {
            when {
                expression {
                    env.AUTOLOC_PUBLISHED_COMMIT &&
                    env.AUTOLOC_PUBLISHED_COMMIT == env.AUTOLOC_TESTED_COMMIT &&
                    !env.CHANGE_ID &&
                    (!env.BRANCH_NAME || env.BRANCH_NAME == 'main') &&
                    env.AUTOLOC_CHECKOUT_BRANCH in ['main', 'origin/main', 'refs/heads/main', 'refs/remotes/origin/main']
                }
            }
            steps {
                withCredentials([
                        usernamePassword(credentialsId: 'autoloc-gitlab-registry',
                                usernameVariable: 'REGISTRY_USERNAME', passwordVariable: 'REGISTRY_TOKEN'),
                        string(credentialsId: 'autoloc-deploy-postgres', variable: 'DEPLOY_POSTGRES_PASSWORD')
                ]) {
                    powershell '''
                        $ErrorActionPreference = 'Stop'
                        $commit = & git rev-parse HEAD
                        if ($LASTEXITCODE -ne 0 -or $commit -notmatch '^[0-9a-f]{40}$' -or
                            $commit -ne $env:AUTOLOC_PUBLISHED_COMMIT) {
                            throw 'Le déploiement exige le commit testé et publié.'
                        }
                        if ([string]::IsNullOrEmpty($env:DEPLOY_POSTGRES_PASSWORD)) {
                            throw 'Credential PostgreSQL Deploy absent.'
                        }
                        $env:IMAGE_TAG = $commit
                        $endpoint = & docker context inspect --format '{{.Endpoints.docker.Host}}'
                        if ($LASTEXITCODE -ne 0 -or -not $endpoint) { throw 'Moteur Docker introuvable.' }
                        $configuration = Join-Path ([System.IO.Path]::GetTempPath()) ('autoloc-deploy-registry-' + [guid]::NewGuid())
                        New-Item -ItemType Directory -Path $configuration | Out-Null
                        try {
                            Write-Host 'Registre ciblé : registry.gitlab.com'
                            $usernamePresent = -not [string]::IsNullOrEmpty($env:REGISTRY_USERNAME)
                            $tokenPresent = -not [string]::IsNullOrEmpty($env:REGISTRY_TOKEN)
                            Write-Host "REGISTRY_USERNAME présente : $usernamePresent"
                            Write-Host "REGISTRY_TOKEN présente : $tokenPresent"
                            if (-not $usernamePresent -or -not $tokenPresent) {
                                throw 'Credential du registre incomplet.'
                            }
                            if ($env:REGISTRY_USERNAME -match '["\\r\\n]') {
                                throw 'Username du registre invalide.'
                            }
                            $encodageInitial = [Console]::InputEncoding
                            try {
                                [Console]::InputEncoding = New-Object System.Text.UTF8Encoding($false)
                                $demarrage = New-Object System.Diagnostics.ProcessStartInfo
                                $demarrage.FileName = (Get-Command docker.exe -ErrorAction Stop).Source
                                $demarrage.Arguments = '--config "{0}" --host "{1}" login registry.gitlab.com --username "{2}" --password-stdin' -f $configuration, $endpoint, $env:REGISTRY_USERNAME
                                $demarrage.UseShellExecute = $false
                                $demarrage.CreateNoWindow = $true
                                $demarrage.RedirectStandardInput = $true
                                $demarrage.RedirectStandardOutput = $true
                                $demarrage.RedirectStandardError = $true
                                $processus = New-Object System.Diagnostics.Process
                                $processus.StartInfo = $demarrage
                                try {
                                    if (-not $processus.Start()) { throw 'Démarrage de docker login impossible.' }
                                    $sortie = $processus.StandardOutput.ReadToEndAsync()
                                    $erreur = $processus.StandardError.ReadToEndAsync()
                                    # Écriture UTF-8 directe, sans BOM, conversion du pipeline ni ajout de fin de ligne.
                                    $octets = [System.Text.Encoding]::UTF8.GetBytes($env:REGISTRY_TOKEN)
                                    $processus.StandardInput.BaseStream.Write($octets, 0, $octets.Length)
                                    $processus.StandardInput.Close()
                                    $processus.WaitForExit()
                                    $null = $sortie.GetAwaiter().GetResult()
                                    $null = $erreur.GetAwaiter().GetResult()
                                    Write-Host "Code de retour de docker login : $($processus.ExitCode)"
                                    if ($processus.ExitCode -ne 0) { throw 'Authentification au registre en échec.' }
                                } finally {
                                    $processus.Dispose()
                                }
                            } finally {
                                [Console]::InputEncoding = $encodageInitial
                            }
                            $compose = @('--config', $configuration, '--host', $endpoint,
                                'compose', '--env-file', '.env.example',
                                '-f', 'docker-compose.deploy.yml', '-p', 'autoloc-deploy')
                            docker @compose config --quiet
                            if ($LASTEXITCODE -ne 0) { throw 'Configuration Deploy invalide.' }
                            docker @compose pull
                            if ($LASTEXITCODE -ne 0) { throw 'Téléchargement des images Deploy en échec.' }
                            docker @compose up -d --no-build
                            if ($LASTEXITCODE -ne 0) { throw 'Démarrage Deploy en échec.' }
                            $pret = $false
                            for ($essai = 0; $essai -lt 60; $essai++) {
                                $db = & docker @compose ps -q db
                                if ($LASTEXITCODE -ne 0 -or -not $db) { throw 'Conteneur PostgreSQL Deploy introuvable.' }
                                $sante = & docker --config $configuration --host $endpoint inspect --format '{{.State.Health.Status}}' $db
                                if ($LASTEXITCODE -ne 0) { throw 'Lecture du healthcheck Deploy impossible.' }
                                if ($sante -eq 'healthy') {
                                    try {
                                        $categories = Invoke-WebRequest 'http://localhost:34200/api/categories' -UseBasicParsing -TimeoutSec 5
                                        $vehicules = Invoke-WebRequest 'http://localhost:34200/api/vehicules' -UseBasicParsing -TimeoutSec 5
                                        $null = $categories.Content | ConvertFrom-Json
                                        $null = $vehicules.Content | ConvertFrom-Json
                                        if ($categories.StatusCode -eq 200 -and $vehicules.StatusCode -eq 200 -and
                                            $categories.Content.TrimStart().StartsWith('[') -and
                                            $vehicules.Content.TrimStart().StartsWith('[')) {
                                            $pret = $true
                                            break
                                        }
                                    } catch { }
                                }
                                Start-Sleep -Seconds 2
                            }
                            if (-not $pret) { throw 'PostgreSQL ou les API Deploy ne sont pas prêts.' }
                            docker @compose ps
                            if ($LASTEXITCODE -ne 0) { throw "Lecture de l’état Deploy impossible." }
                            Write-Host "Déploiement validé pour le commit $commit."
                        } finally {
                            try {
                                docker --config $configuration --host $endpoint logout registry.gitlab.com
                                if ($LASTEXITCODE -ne 0) { throw 'Déconnexion du registre en échec.' }
                            } finally {
                                $fichier = Join-Path $configuration 'config.json'
                                if (Test-Path -LiteralPath $fichier) { Remove-Item -LiteralPath $fichier }
                                Remove-Item -LiteralPath $configuration
                            }
                        }
                    '''
                }
            }
        }
    }

    post {
        always {
            script {
                try {
                    try {
                        junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/TEST-*.xml,frontend/test-results/junit.xml,tests-e2e/target/surefire-reports/TEST-*.xml'
                    } finally {
                        archiveArtifacts allowEmptyArchive: true, artifacts: 'tests-e2e/target/screenshots/*.png'
                    }
                } finally {
                    if (env.AUTOLOC_COMPOSE_STARTED == 'true') {
                        try {
                            def projetAttendu = "autoloc-ci-${env.JOB_NAME.hashCode().toString().replace('-', 'n')}-${env.BUILD_NUMBER}"
                            if (!env.AUTOLOC_CI_PROJECT?.startsWith('autoloc-ci-') ||
                                    env.AUTOLOC_CI_PROJECT != projetAttendu) {
                                error('Nettoyage refusé : le projet CI ne correspond pas au build courant.')
                            }
                            timeout(time: 3, unit: 'MINUTES') {
                                // Compose exige une valeur pour interpoler le fichier, même pour down.
                                // Cette valeur temporaire ne sert à aucune connexion PostgreSQL.
                                withEnv(['POSTGRES_PASSWORD=compose-cleanup-only']) {
                                    powershell '''
                                        $ErrorActionPreference = 'Stop'
                                        if ($env:AUTOLOC_CI_PROJECT -notmatch '^autoloc-ci-(n?[0-9]+)-[0-9]+$' -or
                                            -not $env:AUTOLOC_CI_PROJECT.EndsWith("-$env:BUILD_NUMBER")) {
                                            throw 'Nom du projet CI invalide.'
                                        }
                                        try {
                                            docker compose --env-file .env.example -f docker-compose.yml -p $env:AUTOLOC_CI_PROJECT logs --no-color --tail 60
                                            if ($LASTEXITCODE -ne 0) {
                                                Write-Warning 'Lecture des logs CI impossible. Le nettoyage sera tout de même tenté.'
                                            }
                                        } finally {
                                            docker compose --env-file .env.example -f docker-compose.yml -p $env:AUTOLOC_CI_PROJECT down --remove-orphans
                                            if ($LASTEXITCODE -ne 0) { throw 'Nettoyage Compose CI en échec.' }
                                        }
                                    '''
                                }
                            }
                        } catch (erreurNettoyage) {
                            echo "ERREUR de nettoyage CI pour ${env.AUTOLOC_CI_PROJECT} : ${erreurNettoyage.message}"
                            if (currentBuild.currentResult == 'SUCCESS' || currentBuild.currentResult == 'UNSTABLE') {
                                currentBuild.result = 'FAILURE'
                            }
                        }
                    } else {
                        echo 'Aucun démarrage Compose CI tenté pour ce build : nettoyage sans objet.'
                    }
                }
            }
        }
    }
}
