#!/bin/bash

echo "=========================================="
echo "生成密钥协商协议测试证书"
echo "=========================================="

KEYSTORE_PASS="changeit"
DNAME_INITIATOR="CN=Initiator, OU=KeyAgreement, O=Test, L=Beijing, ST=Beijing, C=CN"
DNAME_RESPONDER="CN=Responder, OU=KeyAgreement, O=Test, L=Beijing, ST=Beijing, C=CN"

# 创建目录
mkdir -p "$(dirname "$0")"
cd "$(dirname "$0")" || exit

echo ""
echo "[1/6] 生成CA密钥对..."
keytool -genkeypair -alias ca -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "CN=CA, OU=KeyAgreement, O=Test, L=Beijing, ST=Beijing, C=CN" \
  -keystore ca.jks -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" -ext bc:c

echo ""
echo "[2/6] 导出CA证书..."
keytool -exportcert -alias ca -keystore ca.jks -storepass "$KEYSTORE_PASS" -file ca.cer

echo ""
echo "[3/6] 生成发起方密钥库..."
keytool -genkeypair -alias initiator -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "$DNAME_INITIATOR" \
  -keystore initiator.jks -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS"

echo ""
echo "[4/6] 生成响应方密钥库..."
keytool -genkeypair -alias responder -keyalg RSA -keysize 2048 -validity 3650 \
  -dname "$DNAME_RESPONDER" \
  -keystore responder.jks -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS"

echo ""
echo "[5/6] 创建信任库..."
keytool -importcert -alias ca -keystore truststore.jks -storepass "$KEYSTORE_PASS" \
  -file ca.cer -noprompt

echo ""
echo "[6/6] 导入证书到信任库..."
keytool -importcert -alias initiator -keystore truststore.jks -storepass "$KEYSTORE_PASS" \
  -file initiator.cer -noprompt 2>/dev/null || echo "证书已存在或需要先生成"

echo ""
echo "=========================================="
echo "证书生成完成！"
echo "=========================================="
echo ""
echo "生成的文件:"
echo "  - ca.jks          (CA密钥库)"
echo "  - ca.cer          (CA证书)"
echo "  - initiator.jks   (发起方密钥库)"
echo "  - responder.jks   (响应方密钥库)"
echo "  - truststore.jks  (信任库)"
echo ""
echo "密钥库密码: $KEYSTORE_PASS"
echo ""
