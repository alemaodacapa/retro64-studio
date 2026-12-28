# Retro64 Studio — APK exclusivo de homologação da monetização

O pacote QA br.com.hubplayer.retro64studio.monetizationpreview é separado do app principal, Classic Preview e Hardening Preview. Ele não substitui instalações e saves existentes. Assinatura debug para testes; nunca publicar na loja ou cobrar pelo APK.

- Exibe somente anúncios de demonstração do Google (IDs de amostra); nunca gera tráfego faturável.
- O checkout Pix/Mercado Pago e a biblioteca Billing ficam desativados. Não tem compra verdadeira.
- Abra a biblioteca, confirme consentimento se solicitado e observe o anúncio de teste ou fallback. Toque em Premium, escolha Simular Premium. Anúncios, inclusive os da casa, devem desaparecer. Abra um jogo em retrato, volte à biblioteca e confirme a ausência. Em Premium, simule versão gratuita para conferir o retorno dos anúncios de teste. Repita com rotação da tela e ao retornar do background.
- A opção de simulação exige, simultaneamente, o pacote QA exato, assinatura/flag de debug e metadado QA. Ela não grava licenças reais e não existe para usuários da versão oficial.
- Instale de origem confiável; mantenha Play Protect ativo. Uma nova assinatura debug pode exigir reinstalação apenas do pacote QA e não deve tocar instalações anteriores.
- O teste físico e a compra com testadores licenciados na Google Play permanecem etapas distintas.
