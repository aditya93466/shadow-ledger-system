# AWS Deployment Guide

This guide details the step-by-step process to deploy the **Event Service** to AWS EC2 using Amazon Elastic Container Registry (ECR).

## Prerequisites
1.  **AWS Account** and AWS CLI installed and configured locally (`aws configure`).
2.  **Docker** installed locally.
3.  **SSH Key Pair** created in AWS console (e.g., `shadow-key.pem`).

---

## Phase 1: Push Image to AWS ECR

1.  **Create Repository**
    ```bash
    aws ecr create-repository --repository-name event-service --region us-east-1
    ```

2.  **Authenticate Docker to ECR**
    Replace `<AWS_ACCOUNT_ID>` with your ID (found in top right of console).
    ```bash
    aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <AWS_ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com
    ```

3.  **Build & Tag Image**
    ```bash
    docker build -t event-service ./event-service
    docker tag event-service:latest <AWS_ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com/event-service:latest
    ```

4.  **Push to ECR**
    ```bash
    docker push <AWS_ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com/event-service:latest
    ```

---

## Phase 2: Launch EC2 Instance

1.  Go to **EC2 Dashboard** -> **Launch Instance**.
2.  **Name**: ShadowLedgerNode
3.  **OS Image**: Amazon Linux 2023.
4.  **Instance Type**: `t2.micro` (Free Tier eligible).
5.  **Key Pair**: Select `shadow-key`.
6.  **Network Settings**:
    *   **Allow SSH traffic** from "My IP".
    *   **Allow Custom TCP** on port `8081` (Event Service port) from "Anywhere" (0.0.0.0/0).
7.  **IAM Instance Profile** (Important for ECR Pull):
    *   Create a role with `AmazonEC2ContainerRegistryReadOnly` policy and attach it to the instance.

---

## Phase 3: Run on EC2

1.  **SSH into Instance**:
    ```bash
    ssh -i "shadow-key.pem" ec2-user@<PUBLIC_IP>
    ```

2.  **Install Docker**:
    ```bash
    sudo yum update -y
    sudo yum install docker -y
    sudo service docker start
    sudo usermod -a -G docker ec2-user
    # Disconnect and reconnect to apply group permissions
    exit
    ssh -i "shadow-key.pem" ec2-user@<PUBLIC_IP>
    ```

3.  **Authenticate to ECR (on EC2)**:
    ```bash
    aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin <AWS_ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com
    ```

4.  **Run Container**:
    _Note: For a full system, you would need Kafka/DB reachable. For this demo, we assume they are external or we are just testing the artifact startup._
    ```bash
    docker run -d \
      --name event-service \
      -p 8081:8081 \
      -e SPRING_PROFILES_ACTIVE=prod \
      -e SPRING_DATASOURCE_URL=jdbc:postgresql://<DB_HOST>:5432/shadowledger \
      -e SPRING_KAFKA_BOOTSTRAP_SERVERS=<KAFKA_HOST>:9092 \
      <AWS_ACCOUNT_ID>.dkr.ecr.us-east-1.amazonaws.com/event-service:latest
    ```

---

## Phase 4: Verification

1.  **Check Logs**:
    ```bash
    docker logs -f event-service
    ```
2.  **Test Endpoint** (From your local machine):
    ```bash
    curl http://<PUBLIC_IP>:8081/actuator/health
    ```
    Expected output: `{"status":"UP"}`

---

## Troubleshooting
*   **Connection Refused**: Check EC2 Security Group allows Inbound TCP 8081.
*   **Docker Pull Access Denied**: Ensure EC2 IAM Role has `AmazonEC2ContainerRegistryReadOnly`.
