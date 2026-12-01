# MapOnFit

Aplicativo Android para navegação GPS a pé com instruções espelhadas para smartbands sem mapa nativo (como Galaxy Fit e similares).

Em vez de exigir um app dedicado no relógio, o serviço em segundo plano acompanha o trajeto e atualiza uma notificação de alta prioridade com setas e distância até a próxima curva. O sistema do Android espelha essas atualizações direto no pulso.

## Funcionalidades

- Visualização da rota no Google Maps SDK antes de iniciar a caminhada.
- Escolha entre rotas alternativas calculadas via OpenRouteService.
- Acompanhamento de posição via `FusedLocationProviderClient` em `ForegroundService`.
- Detecção de saída da rota (tolerância de 40 m) com recálculo automático em segundo plano.

## Tecnologias

- Kotlin, Jetpack Compose e Material 3
- Google Maps Compose (`maps-compose` / `maps-utils`)
- Coroutines, StateFlow, Retrofit2 e OkHttp
- `secrets-gradle-plugin` para injeção das chaves de API via `local.properties`

## Como rodar localmente

1. Clone este repositório:
   ```bash
   git clone https://github.com/thepreiss/maponfit-public.git
   ```
2. Crie ou edite o arquivo `local.properties` na raiz do projeto com suas chaves gratuitas (Google Maps Android SDK e OpenRouteService):
   ```properties
   MAPS_API_KEY=SUA_CHAVE_GOOGLE_MAPS
   ORS_API_KEY=SUA_CHAVE_OPENROUTESERVICE
   ```
3. Abra no Android Studio e execute o módulo `app`.

## Observação de uso

No aplicativo complementar da pulseira (ex.: Galaxy Wearable), habilite o encaminhamento de notificações para o **MapOnFit** e deixe o uso de bateria do app como irrestrito para evitar suspensão do GPS em caminhadas longas.
