import { AuthProvider } from "./AuthProvider";
import { useAuth } from "./auth-context";
import { Equalizer } from "./components/Equalizer";
import { NoticeBanner } from "./components/NoticeBanner";
import { ListIcon, NoteIcon, PlayIcon, SearchIcon, UploadIcon } from "./icons";
import LibraryPage from "./pages/LibraryPage";
import LoginPage from "./pages/LoginPage";
import RegisterPage from "./pages/RegisterPage";
import "./App.css";

function AuthScreen() {
  const { authView, notice, dismissNotice } = useAuth();
  return (
      <div className="auth">
        <aside className="auth__hero">
          <div className="brand">
          <span className="brand__mark">
            <NoteIcon size={22} />
          </span>
            <span className="brand__name">SoundSpace</span>
          </div>
          <h1 className="auth__title">
            Your music.
            <br />
            <span className="grad-text">Your space.</span>
          </h1>
          <p className="auth__lead">
            A personal track library: store, organize, search and play — all in one place.
          </p>
          <div className="auth__stage" aria-hidden="true">
            <div className="vinyl">
              <div className="vinyl__label">
                <NoteIcon size={26} />
              </div>
            </div>
            <Equalizer bars={28} className="auth__eq" />
          </div>
          <ul className="auth__features">
            <li>
              <UploadIcon size={18} /> Upload and store tracks
            </li>
            <li>
              <ListIcon size={18} /> Playlists for every mood
            </li>
            <li>
              <SearchIcon size={18} /> Search by title and artist
            </li>
            <li>
              <PlayIcon size={18} /> A player right in your browser
            </li>
          </ul>
        </aside>
        <main className="auth__panel">
          {notice && <NoticeBanner notice={notice} onDismiss={dismissNotice} />}
          <div className="card" key={authView}>
            {authView === "login" ? <LoginPage /> : <RegisterPage />}
          </div>
          <p className="auth__foot">SoundSpace · personal music library</p>
        </main>
      </div>
  );
}

// function Shell() {
//   const { user, checkingSession, sessionError, retrySession } = useAuth();
//
//   if (checkingSession || sessionError) {
//     return (
//         <main className="lib-main" aria-busy={checkingSession}>
//           {checkingSession ? (
//               <p role="status">Checking your session…</p>
//           ) : (
//               <>
//                 <p role="alert">{sessionError}</p>
//                 <button type="button" className="btn btn--ghost" onClick={retrySession}>Try again</button>
//               </>
//           )}
//         </main>
//     );
//   }
//
//   return user ? <LibraryPage key={user.id} user={user} /> : <AuthScreen />;
// }

function Shell() {
  const { user } = useAuth();
  return user ? <LibraryPage /> : <AuthScreen />;
}

export default function App() {
  return (
      <AuthProvider>
        <Shell />
      </AuthProvider>
  );
}
