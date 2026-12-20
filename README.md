# Lançador

Tela inicial para Android feita só de texto: os apps e os atalhos numa única lista em ordem
alfabética, com a aparência do próprio sistema (fundo, letra, fonte e modo claro ou escuro), e
a previsão do tempo na barra de título. Nenhum ícone, nenhuma imagem, nenhuma animação própria.

A versão 1.0, em verde sobre preto e sem rede, continua disponível na tag `v1.0` e na seção
Releases.

## Uso

Na tela principal:

- Toque: abre o app ou o atalho.
- Toque longo: abre as informações do app (para um atalho, as do app que o criou).
- Botão Início: volta ao topo da lista e fecha as outras telas, se estiverem abertas.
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

## Previsão do tempo

A barra de título da tela principal é um botão com a temperatura atual e a hora da última
atualização do tempo que deu certo, por exemplo "26° (00:42)". A hora segue o formato de 12 ou 24
horas do aparelho.

- Sempre que a tela principal aparece, se o tempo tiver mais de uma hora, o Lançador o atualiza
  sem travar nada; o botão mostra "Atualizando" e continua tocável.
- Um toque no botão atualiza tudo e abre uma janela de espera, "Atualizando a previsão do
  tempo.", que trava a tela até a tela Previsão do tempo abrir ou a falha aparecer. Ela não fecha
  com Voltar. Se uma atualização automática já estiver em andamento, o toque a aproveita. A busca
  inteira tem prazo de 15 segundos.
- Se a atualização do tempo falhar, o botão mostra a falha no lugar da temperatura: "Sem
  internet", "Sem localização", "Localização desligada", "Sem permissão de localização", "Tempo
  esgotado" ou "Falha no Open-Meteo".
- A tela Previsão do tempo só abre se o tempo tiver menos de uma hora. Se o toque falhar e o
  tempo guardado tiver menos de uma hora, ela abre com ele e avisa a falha no primeiro item.
- Se só o nome do lugar falhar, a tela abre normalmente, e o item da localização avisa.

A tela Previsão do tempo é uma lista, um item por informação: a localização (bairro e cidade);
tempo atual, umidade, vento e chuva no momento; condição, mínima, máxima, chance de chuva e índice
ultravioleta de hoje; nascer e pôr do sol; os próximos seis dias; a fase da lua, o percentual
iluminado e se está crescendo ou diminuindo; a idade da lua; a distância da lua à Terra; a
próxima fase, em quantos dias e por volta de que horas; a hora da atualização do tempo; e as
fontes.

De onde vem cada coisa:

- Tempo: [Open-Meteo](https://open-meteo.com/), sem chave e sem cadastro. Os dados estão sob a
  licença [Creative Commons Atribuição 4.0](https://creativecommons.org/licenses/by/4.0/deed.pt_BR).
- Nome do lugar: o Geocoder do Android, que na maioria dos aparelhos consulta o Google. Como a
  localização é aproximada, o bairro pode sair trocado perto das divisas; se não houver bairro,
  aparece só a cidade.
- Lua: calculada no próprio aparelho, sem rede, com o algoritmo do moontool, de John Walker. Os
  valores são os do instante em que a tela abre. Comparado ao Observatório Naval dos Estados
  Unidos e ao JPL, da NASA, de 1990 a 2099: iluminação a menos de 0,2 ponto, distância a menos de
  1%, datas das fases a menos de 5 minutos.

A localização é a aproximada, pedida ao sistema só na hora de atualizar, com a tela principal à
vista. Ao Open-Meteo vão coordenadas com duas casas decimais, cerca de um quilômetro. Nada roda
em segundo plano.

## Permissões

- Internet: para buscar a previsão.
- Localização aproximada: o Android pergunta na primeira vez. Se for negada, o botão mostra
  "Sem permissão de localização"; quando o sistema já não pergunta mais, o toque no botão abre
  as informações do Lançador, onde a permissão pode ser dada.

## Instalar

1. Baixe o instalador `Lancador-2.0.apk` na seção Releases do repositório
   (<https://github.com/lucasantoniocwb/lancador/releases>).
2. A versão 2.0 tem assinatura diferente da 1.0 e não se instala por cima dela. Se a 1.0
   estiver instalada, desinstale-a antes; os apps ocultos e os atalhos fixados se perdem.
3. Instale o `Lancador-2.0.apk`.
4. Em Configurações, Apps, Apps padrão, App de tela inicial, escolha "Lançador".

Requer Android 16 (API 36) ou mais novo.

## Compilar

Precisa do JDK 17 ou mais novo e do SDK do Android com a plataforma 37.2 e as build-tools
37.0.0. Informe onde está o SDK pela variável `ANDROID_HOME` ou num arquivo `local.properties`
com a linha `sdk.dir=/caminho/do/sdk`. Depois rode:

    ./gradlew assembleRelease

O instalador sai em `app/build/outputs/apk/release/`. Para sair assinado, ponha a chave na pasta
`chaves`, que o Git ignora, com um arquivo `chaves/chave.properties` contendo as linhas
`arquivo=`, `senha=` e `apelido=`.

## Arquivos

- `Lista.kt`: a lista, mantida na memória enquanto o processo vive. Um fio próprio lê os
  nomes, ordena (no idioma do aparelho, sem diferença de acentos nem de maiúsculas) e entrega
  à tela. Também abre itens e informações, guarda os ocultos e monta a lista das telas.
- `Tempo.kt`: a previsão do tempo. Um fio próprio busca a localização, o tempo e o nome do lugar;
  guarda o último tempo que deu certo; monta o texto da barra e os itens da tela Previsão do tempo.
- `Lua.kt`: a lua, calculada no aparelho: fase, iluminação, idade, distância e próxima fase.
- `Principal.kt`: a tela inicial, com o botão da previsão na barra de título e a janela de espera.
- `Configurar.kt`: a tela Configurar tela.
- `Previsao.kt`: a tela Previsão do tempo.
- `Fixar.kt`: aceita os pedidos de atalho.

Não há arquivos de recursos: a aparência é a do tema do sistema `Theme.DeviceDefault.DayNight`.

## Limitações

- Só o perfil principal: apps do perfil de trabalho e do espaço privado não aparecem.
- Não exibe widgets; apps que pedem para pôr um widget na tela inicial não conseguem.
- Atalhos ficam só ocultáveis: o Lançador não tem a opção de removê-los.
- A temperatura é a estimada pelos modelos meteorológicos para o local, não a medida por um
  termômetro.

## Licença

Copyright (C) 2026 Lucas Antonio Ferreira de Oliveira.

O Lançador é software livre: você pode redistribuí-lo e modificá-lo nos termos da GNU General
Public License, publicada pela Free Software Foundation, na versão 3 da licença ou, a seu
critério, em qualquer versão posterior. O texto completo está no arquivo `COPYING`.

Este programa é distribuído na esperança de que seja útil, mas SEM NENHUMA GARANTIA, nem mesmo
a garantia implícita de COMERCIABILIDADE ou de ADEQUAÇÃO A UM PROPÓSITO ESPECÍFICO.

Os arquivos `gradlew`, `gradlew.bat` e `gradle/wrapper/` são do Gradle, distribuídos sob a
Apache License, versão 2.0.
