import AppShell from './components/AppShell/AppShell';
import RegisterForm from './components/RegisterForm/RegisterForm';
import './styles/tokens.css';

function App() {
  return (
    <AppShell>
      <RegisterForm />
    </AppShell>
  );
}

export default App;