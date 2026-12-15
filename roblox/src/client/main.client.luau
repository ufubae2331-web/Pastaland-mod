-- Punto de entrada del cliente: arranca la interfaz y los controles.
local UI = script.Parent:WaitForChild("UI")

require(UI.Efectos).iniciar()
require(UI.Tienda).iniciar()
require(UI.Lobby).iniciar()
require(UI.HUD).iniciar()
require(script.Parent:WaitForChild("Conduccion")).iniciar()
