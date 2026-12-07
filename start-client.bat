@echo off
chcp 65001 >nul
title My Wallet Desktop Client (TCP Socket)
echo Dang mo My Wallet Desktop Client (ket noi TCP Socket 9090)...
start "" javaw -jar "%~dp0desktop-client\target\my-wallet-client.jar"
