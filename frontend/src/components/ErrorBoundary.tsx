import { Component, type ErrorInfo, type ReactNode } from 'react';

interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

export class ErrorBoundary extends Component<
  ErrorBoundaryProps,
  ErrorBoundaryState
> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    if (import.meta.env.DEV) {
      console.error('Unhandled render error:', error, info);
    }
  }

  private handleReload = () => {
    this.setState({ hasError: false });
    window.location.assign('/');
  };

  render() {
    if (this.state.hasError) {
      return (
        <main className="error-fallback" role="alert">
          <div className="error-fallback__card">
            <p className="eyebrow">Unexpected error</p>
            <h1>Something went wrong</h1>
            <p className="muted">
              The interface hit an unexpected problem. Reloading returns you to
              the Rento home screen.
            </p>
            <button
              type="button"
              className="btn btn--primary"
              onClick={this.handleReload}
            >
              Return home
            </button>
          </div>
        </main>
      );
    }

    return this.props.children;
  }
}
