# hmpps-book-a-video-link-api
[![Ministry of Justice Repository Compliance Badge](https://github-community.service.justice.gov.uk/repository-standards/api/hmpps-book-a-video-link-api/badge?style=flat)](https://github-community.service.justice.gov.uk/repository-standards/hmpps-book-a-video-link-api)
[![Docker Repository on ghcr](https://img.shields.io/badge/ghcr.io-repository-2496ED.svg?logo=docker)](https://ghcr.io/ministryofjustice/hmpps-book-a-video-link-api)
[![API docs](https://img.shields.io/badge/API_docs-view-85EA2D.svg?logo=swagger)](https://book-a-video-link-api-dev.prison.service.justice.gov.uk/swagger-ui/index.html#/)

API to support the front end service allowing court and probation users to book and manage video link hearings/appointments with people in prison.

## Building the project

Tools required:

* JDK v25+
* Kotlin (Intellij)
* docker
* docker-compose

Useful tools but not essential:

* KUBECTL not essential for building the project but will be needed for other tasks. Can be installed with `brew`.
* [k9s](https://k9scli.io/) a terminal based UI to interact with your Kubernetes clusters. Can be installed with `brew`.
* [jq](https://jqlang.github.io/jq/) a lightweight and flexible command-line JSON processor. Can be installed with `brew`.

### Start up the docker dependencies using the docker-compose file.
```
docker-compose up --remove-orphans
```

## Install gradle and build the project

```
./gradlew
```

```
./gradlew clean build
```

## Running the service

There are two key environment variables needed to run the service. The system client id and secret used to retrieve the OAuth 2.0 access token needed for service to service API calls can be set as local environment variables.
This allows API calls made from this service that do not use the caller's token to successfully authenticate.

Add the following to a local `.env` file in the root folder of this project (_you can extract the credentials from the dev k8s project namespace_).

N.B. you must escape any '$' characters with '\\$'

```
SYSTEM_CLIENT_ID=<system.client.id>
SYSTEM_CLIENT_SECRET=<system.client.secret>
```

There is a script to help, which sets local profiles, port and DB connection properties to the
values required.

```
./run-local.sh
```
or 
```
./run-localstack.sh
```

When running locally and for integration tests, there are several default values provided for secrets that are 
expected to be provided by the environment:

```
DB_NAME       : The database name
DB_USER       : The database user
DB_PASSWORD   : The database user's password
DPR_USER      : The database username used by Digital Prison Reporting.
DPR_PASSWORD  : The database password used by Digital Prison Reporting.
```

These are provided in the run-local.sh and run-localstack.sh scripts, or by application-test.yaml for integration tests.

In real environments, these are provided from the k8s secrets `rds-postgresql-instance-output` and  `digital-prison-reporting`,
and are automatically read and configured during the helm deployment and service start-up.


## Testing GOV Notify locally

To test Gov Notify emails locally, you just need to add one more variable to your `.env` file.

```
export NOTIFY_API_KEY=<gov.notify.api.key>
```
If you have added it correctly, you will see the log on startup with the following output:

```
Gov Notify emails are enabled
```

# Changes to SAR template

If you are making any changes to the SAR .mustache template, you'll need to regenerate the sar-generated-report.html test file which records what the result of the SAR report generation process should look like. This allows the integration test to run the SAR generation process and compare the output to this file.

To generate the file, simply run the integration test with the below env variable set to true:
SAR_GENERATE_ACTUAL=true

e.g.
SAR_GENERATE_ACTUAL=true ./gradlew integrationTest --tests "uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.integration.sar.SubjectAccessRequestIntegrationTest"

This will output a new file sar-generated-file.html.log into the src/test/resources folder.
It will also create a SAR API response JSON file to test against.
Rename this file to remove the .log extension and copy it into the src/test/resources/sar directory to act as the new template for comparison.

[Further info here](https://github.com/ministryofjustice/hmpps-subject-access-request-lib/blob/main/README.md)