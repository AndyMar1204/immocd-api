package cd.immo.api.controller;

import cd.immo.api.security.GoogleTokenVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Page publique qui permet de s'authentifier puis de demander la suppression du compte. */
@RestController
@RequiredArgsConstructor
public class AccountDeletionController {

    private static final String PAGE = """
            <!doctype html>
            <html lang="fr">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <meta name="description" content="Informations et demande de suppression de compte Immo CD.">
              <title>Supprimer mon compte — Immo CD</title>
              <style>
                :root { color-scheme: light; font-family: system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif; color: #172033; background: #f3f6fb; }
                * { box-sizing: border-box; }
                body { min-height: 100vh; margin: 0; display: grid; place-items: center; padding: 28px 16px; }
                main { width: min(100%, 560px); padding: clamp(24px, 5vw, 42px); background: white; border: 1px solid #e3e9f2; border-radius: 20px; box-shadow: 0 18px 55px #20345416; }
                .brand { color: #2563eb; font-size: .85rem; font-weight: 750; letter-spacing: .12em; text-transform: uppercase; }
                h1 { margin: 12px 0; font-size: clamp(1.7rem, 5vw, 2.2rem); line-height: 1.15; }
                p, li { color: #526078; line-height: 1.65; }
                .notice { margin: 22px 0; padding: 16px; border-radius: 12px; background: #f1f5ff; }
                form { display: grid; gap: 14px; margin-top: 24px; }
                label { display: grid; gap: 7px; color: #26344d; font-weight: 650; }
                input[type=email], input[type=password] { width: 100%; padding: 12px 13px; border: 1px solid #ccd5e3; border-radius: 9px; font: inherit; }
                input:focus { outline: 3px solid #2563eb30; border-color: #2563eb; }
                .confirm { display: flex; align-items: flex-start; gap: 10px; font-weight: 450; }
                .confirm input { margin-top: 5px; }
                button { min-height: 46px; border: 0; border-radius: 9px; padding: 12px 16px; background: #b42318; color: white; font: inherit; font-weight: 700; cursor: pointer; }
                button:disabled { opacity: .6; cursor: wait; }
                #google { display: grid; justify-items: center; gap: 12px; margin-top: 18px; }
                #google[hidden] { display: none; }
                #message { min-height: 1.5em; margin-bottom: 0; }
                #message.error { color: #b42318; } #message.success { color: #137547; }
                .small { font-size: .9rem; }
              </style>
            </head>
            <body>
            <main>
              <div class="brand">Immo CD</div>
              <h1>Suppression du compte</h1>
              <p>Vous pouvez demander la suppression définitive de votre compte Immo CD depuis cette page. Connectez-vous avec l’adresse e-mail et le mot de passe du compte à supprimer, ou avec Google si vous utilisez « Continuer avec Google ».</p>
              <section class="notice" aria-label="Données supprimées">
                <strong>Ce qui sera supprimé</strong>
                <ul>
                  <li>votre profil, votre photo et vos sessions ;</li>
                  <li>vos annonces et leurs photos ;</li>
                  <li>vos favoris, recherches enregistrées et demandes de visite associées.</li>
                </ul>
                <p class="small">Cette action est irréversible. Les données liées au compte seront supprimées de nos systèmes, sous réserve des obligations légales de conservation applicables.</p>
              </section>
              <form id="delete-form">
                <label>Adresse e-mail
                  <input name="email" type="email" autocomplete="username" required>
                </label>
                <label>Mot de passe actuel
                  <input name="password" type="password" autocomplete="current-password" required>
                </label>
                <label class="confirm"><input name="confirm" type="checkbox" required> Je comprends que la suppression est définitive.</label>
                <button id="submit" type="submit">Me connecter et supprimer mon compte</button>
              </form>
              <div id="google" hidden>
                <span class="small">Compte créé avec Google ? Cochez la case ci-dessus, puis :</span>
                <div id="google-button"></div>
              </div>
              <p id="message" role="status" aria-live="polite"></p>
              <p class="small">En cas de difficulté, contactez le support Immo CD.</p>
            </main>
            <script>
              const form = document.getElementById('delete-form');
              const button = document.getElementById('submit');
              const message = document.getElementById('message');
              const googleClientId = '__GOOGLE_CLIENT_ID__';

              // Supprime le compte connecté ; « confirmation » : mot de passe actuel ou jeton Google.
              async function deleteAccount(login, confirmation) {
                const tokens = await login.json();
                message.textContent = 'Suppression du compte en cours…';
                const deletion = await fetch('/api/users/me', {
                  method: 'DELETE',
                  headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${tokens.accessToken}` },
                  body: JSON.stringify(confirmation)
                });
                if (deletion.status === 401) throw new Error('Authentification refusée. Vérifiez vos identifiants et réessayez.');
                if (deletion.status !== 204) throw new Error('La suppression n’a pas abouti. Réessayez plus tard ou contactez le support.');
                form.reset();
                message.className = 'success';
                message.textContent = 'Votre compte et les données associées ont été supprimés.';
              }

              async function deleteWithGoogle(response) {
                message.className = '';
                if (!form.elements.confirm.checked) {
                  message.className = 'error';
                  message.textContent = 'Cochez d’abord la case de confirmation.';
                  return;
                }
                message.textContent = 'Connexion en cours…';
                try {
                  const login = await fetch('/api/auth/google', {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ idToken: response.credential, createAccount: false })
                  });
                  if (!login.ok) {
                    const problem = await login.json().catch(() => null);
                    throw new Error(problem?.message || 'Connexion avec Google impossible. Réessayez.');
                  }
                  await deleteAccount(login, { googleIdToken: response.credential });
                } catch (error) {
                  message.className = 'error';
                  message.textContent = error.message || 'Une erreur est survenue.';
                }
              }

              if (googleClientId) {
                const script = document.createElement('script');
                script.src = 'https://accounts.google.com/gsi/client';
                script.onload = () => {
                  google.accounts.id.initialize({ client_id: googleClientId, callback: deleteWithGoogle });
                  google.accounts.id.renderButton(document.getElementById('google-button'),
                    { theme: 'outline', size: 'large', text: 'continue_with', locale: 'fr' });
                  document.getElementById('google').hidden = false;
                };
                document.head.append(script);
              }

              form.addEventListener('submit', async (event) => {
                event.preventDefault();
                if (!form.reportValidity()) return;
                button.disabled = true;
                message.className = '';
                message.textContent = 'Connexion en cours…';
                const email = form.elements.email.value;
                const password = form.elements.password.value;
                try {
                  const login = await fetch('/api/auth/login', {
                    method: 'POST', headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ email, password })
                  });
                  if (!login.ok) throw new Error('Connexion impossible. Vérifiez vos identifiants puis réessayez.');
                  await deleteAccount(login, { currentPassword: password });
                } catch (error) {
                  message.className = 'error';
                  message.textContent = error.message || 'Une erreur est survenue.';
                } finally {
                  form.elements.password.value = '';
                  button.disabled = false;
                }
              });
            </script>
            </body>
            </html>
            """;

    private final GoogleTokenVerifier googleTokenVerifier;

    @GetMapping(value = "/account/delete", produces = MediaType.TEXT_HTML_VALUE)
    public String deleteAccountPage() {
        String clientId = googleTokenVerifier.webClientId();
        // Seuls les caractères d'un ID client Google sont conservés : la valeur est insérée dans un script.
        return PAGE.replace("__GOOGLE_CLIENT_ID__", clientId == null ? "" : clientId.replaceAll("[^A-Za-z0-9._-]", ""));
    }
}
