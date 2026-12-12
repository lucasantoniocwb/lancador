# Lançador

Tela inicial para Android feita só de texto: os apps e os atalhos numa única lista em ordem
alfabética, em verde fósforo sobre preto, com fonte monoespaçada. Nenhum ícone, nenhuma
imagem, nenhuma animação própria, nenhuma permissão, nenhuma rede.

## Uso

Na tela principal:

- Toque: abre o app ou o atalho.
- Toque longo: abre as informações do app (para um atalho, as do app que o criou).
- Botão Início: volta ao topo da lista e fecha a tela de configuração, se estiver aberta.
- Voltar: não faz nada.

"Configurar tela" é um item da própria lista, em ordem alfabética como os outros. Um toque
abre a tela de configuração; o toque longo abre as informações do próprio Lançador. Ele não
pode ser ocultado.

Na tela Configurar tela, aparecem todos os apps e atalhos, ocultos ou não, cada um com uma
caixa de seleção:

- Toque: marca (oculta) ou desmarca (mostra). Vale na hora, um ou vários, sem salvar.
- Toque longo: menu com "Abrir" e "Informações do app", sem mudar a marca. É assim que se usa
  um app oculto sem trazê-lo de volta à lista.

Atalhos: todo atalho que um app pedir para pôr na tela inicial é aceito, sem perguntar. Por
exemplo, o tempo do Google: no app Google, pesquise "tempo", abra o menu de três pontos do
quadro da previsão e escolha "Adicionar à tela inicial". Só funciona com o Lançador escolhido
como tela inicial; atalhos postos antes, em outro lançador, precisam ser postos de novo.

## Instalar

1. Baixe o instalador `Lancador-1.0.apk` na seção Releases do repositório
   (<https://github.com/lucasantoniocwb/lancador/releases>) e instale-o.
2. Em Configurações, Apps, Apps padrão, App de tela inicial, escolha "Lançador".

Requer Android 16 (API 36) ou mais novo.

## Compilar

Precisa do JDK 17 ou mais novo e do SDK do Android com a plataforma 37.2 e as build-tools
37.0.0. Informe onde está o SDK pela variável `ANDROID_HOME` ou num arquivo `local.properties`
com a linha `sdk.dir=/caminho/do/sdk`. Depois rode:

    ./gradlew assembleRelease

O instalador sai em `app/build/outputs/apk/release/`.

## Arquivos

- `Lista.kt`: a lista, mantida na memória enquanto o processo vive. Um fio próprio lê os
  nomes, ordena (no idioma do aparelho, sem diferença de acentos nem de maiúsculas) e entrega
  à tela. Também abre itens e informações, guarda os ocultos e monta a lista das duas telas.
- `Principal.kt`: a tela inicial.
- `Configurar.kt`: a tela Configurar tela.
- `Fixar.kt`: aceita os pedidos de atalho.
- `res/values/tema.xml` e `res/color/texto.xml`: preto, verde fósforo, fonte monoespaçada e
  seleção invertida (preto sobre verde) em todas as telas e menus.

## Limitações

- Só o perfil principal: apps do perfil de trabalho e do espaço privado não aparecem.
- Não exibe widgets; apps que pedem para pôr um widget na tela inicial não conseguem.
- Atalhos ficam só ocultáveis: o Lançador não tem a opção de removê-los.

## Licença

Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira.

O Lançador é software livre: você pode redistribuí-lo e modificá-lo nos termos da GNU General
Public License, publicada pela Free Software Foundation, na versão 3 da licença ou, a seu
critério, em qualquer versão posterior. O texto completo está no arquivo `COPYING`.

Este programa é distribuído na esperança de que seja útil, mas SEM NENHUMA GARANTIA, nem mesmo
a garantia implícita de COMERCIABILIDADE ou de ADEQUAÇÃO A UM PROPÓSITO ESPECÍFICO.

Os arquivos `gradlew`, `gradlew.bat` e `gradle/wrapper/` são do Gradle, distribuídos sob a
Apache License, versão 2.0.
