#!/bin/bash
# Gera o APK de release assinado com a chave pessoal, que fica fora do repositório.
# Uso: npm run apk   (LOCKIN_CHAVE muda a pasta da chave)
set -euo pipefail
cd "$(dirname "$0")/.."
pasta="${LOCKIN_CHAVE:-$HOME/.local/share/lockin-chave}"

if [ ! -f "$pasta/lockin.jks" ]; then
  echo "Criando a chave em $pasta. Faça uma cópia: sem ela não dá para atualizar o app instalado."
  (umask 077
    mkdir -p "$pasta"
    openssl rand -hex 24 > "$pasta/senha"
    mise exec -- keytool -genkeypair -keystore "$pasta/lockin.jks" -storetype PKCS12 -alias lockin \
      -keyalg RSA -keysize 4096 -validity 20000 -dname "CN=Lockin" \
      -storepass:file "$pasta/senha" -keypass:file "$pasta/senha")
fi

# Leva a versão, o ícone e os plugins do app.json para a pasta android, que é gerada.
npx expo prebuild --platform android --no-install
senha=$(<"$pasta/senha")
# Pelo ambiente, para a senha não aparecer na lista de processos.
cd android
env "ORG_GRADLE_PROJECT_android.injected.signing.store.file=$pasta/lockin.jks" \
    "ORG_GRADLE_PROJECT_android.injected.signing.store.password=$senha" \
    "ORG_GRADLE_PROJECT_android.injected.signing.key.alias=lockin" \
    "ORG_GRADLE_PROJECT_android.injected.signing.key.password=$senha" \
  mise exec -- ./gradlew :app:assembleRelease "-Dorg.gradle.jvmargs=-Xmx3g -XX:MaxMetaspaceSize=1g" -PreactNativeArchitectures=arm64-v8a --build-cache --console=plain
echo "APK: $PWD/app/build/outputs/apk/release/app-release.apk"
