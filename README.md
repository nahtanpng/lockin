# Lock!n

App Android de controle de tempo de tela. Ele mede o uso, bloqueia apps (sempre, por horário ou por limite diário) e faz você esperar **30 minutos** para afrouxar qualquer regra. Apertar uma regra vale na hora.

Feito com React Native, Expo, Tailwind (Uniwind) e um módulo nativo em Kotlin. É para uso pessoal, instalado por APK.

## Rodar

Precisa de Node, [mise](https://mise.jdx.dev) (instala o JDK 17) e do Android SDK em `~/Android/Sdk`.

```bash
npm install
mise install
npm run android      # compila, instala no celular conectado e abre o Metro
```

O app não roda no Expo Go, por causa do módulo nativo.

No celular, libere na própria tela de permissões do app: acessibilidade, acesso ao uso, notificações e bateria. No Android 13 ou mais novo, pode ser preciso antes tocar em "Permitir configurações restritas" nas informações do app.

> **Não use "Forçar parada" no Lock!n:** o Android desliga o serviço de acessibilidade e os bloqueios param até você ligar de novo.

## Gerar o APK

```bash
npm run apk
```

Na primeira vez o script cria a chave de assinatura em `~/.local/share/lockin-chave`. **Guarde uma cópia dessa pasta:** sem ela não dá para atualizar o app sem desinstalar e perder os dados.

As versões de desenvolvimento e de release têm assinaturas diferentes. Para trocar uma pela outra é preciso desinstalar.

Para atualizar o app instalado sem perder as regras, aumente `version` e `versionCode` no `app.json` e instale o APK por cima.

## Widgets

- **Hoje** (2×2): o mostrador do dia, o total e a meta.
- **Tempo por app** (4×2): o mostrador e os apps mais usados.

Os dois podem ser redimensionados e seguem o tema escolhido em Ajustes. Eles se atualizam quando você volta para a tela inicial e, no mínimo, a cada 30 minutos.

O desenho fica em `DesenhoWidget.kt`. `npm run test:nativo` desenha todos os tamanhos em `modules/lockin/android/build/widgets`, sem precisar de celular, e `npm run previas` atualiza as imagens do seletor de widgets.

## Verificar

```bash
npm test             # formatadores e geometria
npm run test:nativo  # regras de bloqueio, espera e relógio
npm run tipos
npm run lint
```

Na versão de desenvolvimento, Ajustes tem um botão que acelera o tempo 60×: a espera de 30 minutos passa em 30 segundos.

## Como funciona

- **Kotlin decide, React Native mostra.** O estado e as regras ficam em `modules/lockin`, porque o bloqueio precisa funcionar com o app fechado.
- **Detecção:** um serviço de acessibilidade recebe a troca de app. Ele lê só o nome do pacote e da janela, nunca o conteúdo.
- **Bloqueio:** uma tela nativa cobre o app, que vai para o fundo.
- **Medição:** `UsageStatsManager` do Android.
- **Espera:** usa o relógio interno do aparelho, então mudar a hora não adianta.

## Limites conhecidos

- Desinstalar o app ou desligar a acessibilidade fura a espera.
- Vídeo em janela flutuante não é bloqueado.
- Mudar a data do aparelho zera o limite diário.
