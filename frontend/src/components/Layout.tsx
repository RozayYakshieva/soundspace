import { Outlet } from 'react-router-dom'
import Sidebar from './Sidebar'
import { Player } from './Player'

export default function Layout() {
    return (
        <div className="app-layout">
            <Sidebar />
            <main className="app-content">
                <Outlet />
            </main>
            {/* Global Player rendered on all authenticated layout pages */}
            <Player />
        </div>
    )
}