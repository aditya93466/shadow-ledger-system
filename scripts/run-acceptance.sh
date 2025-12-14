#!/bin/bash
# Script to run acceptance tests
set -e

echo "Installing Python dependencies..."
python3 -m pip install requests

echo "Running E2E Acceptance Tests..."
python3 scripts/e2e_tests.py
