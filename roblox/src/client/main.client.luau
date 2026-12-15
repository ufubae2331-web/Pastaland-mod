--!strict
-- Punto de entrada del cliente.
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Config = require(ReplicatedStorage.Shared.Config)

print(`[Cliente] Hola {Players.LocalPlayer.Name}, bienvenido a {Config.NOMBRE_JUEGO}`)
