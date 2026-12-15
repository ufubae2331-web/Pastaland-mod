-- Lee el volante del conductor (teclado, mando, joystick táctil o botones grandes) y lo envía.
local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local RunService = game:GetService("RunService")
local UserInputService = game:GetService("UserInputService")

local Remotos = require(ReplicatedStorage:WaitForChild("Shared").Remotos)
local Estado = require(script.Parent.Estado)

local Conduccion = {
	-- Los botones táctiles del HUD escriben aquí (-1, 0 o 1).
	tactilVolante = 0,
	tactilAcelerador = 0,
}

local controles = nil
local function obtenerControles()
	if controles then
		return controles
	end
	local ok, modulo = pcall(function()
		local scripts = Players.LocalPlayer:WaitForChild("PlayerScripts")
		return require(scripts:WaitForChild("PlayerModule") :: ModuleScript)
	end)
	if ok and modulo then
		controles = (modulo :: any):GetControls()
	end
	return controles
end

local function teclado(): (number, number)
	local volante, acelerador = 0, 0
	if UserInputService:IsKeyDown(Enum.KeyCode.A) or UserInputService:IsKeyDown(Enum.KeyCode.Left) then
		volante -= 1
	end
	if UserInputService:IsKeyDown(Enum.KeyCode.D) or UserInputService:IsKeyDown(Enum.KeyCode.Right) then
		volante += 1
	end
	if UserInputService:IsKeyDown(Enum.KeyCode.W) or UserInputService:IsKeyDown(Enum.KeyCode.Up) then
		acelerador += 1
	end
	if UserInputService:IsKeyDown(Enum.KeyCode.S) or UserInputService:IsKeyDown(Enum.KeyCode.Down) then
		acelerador -= 1
	end
	return volante, acelerador
end

function Conduccion.iniciar()
	local evento = Remotos.evento("Conducir")
	local ultimoV, ultimoA, ultimoEnvio = 0, 0, 0
	RunService.RenderStepped:Connect(function()
		local p = Estado.partida
		if not p or p.fase ~= "viaje" or not p.eresConductor then
			if ultimoV ~= 0 or ultimoA ~= 0 then
				ultimoV, ultimoA = 0, 0
				evento:FireServer(0, 0)
			end
			return
		end
		local volante, acelerador = teclado()
		if volante == 0 and acelerador == 0 then
			local c = obtenerControles()
			if c then
				local mover: Vector3 = c:GetMoveVector()
				volante, acelerador = mover.X, -mover.Z
			end
		end
		if Conduccion.tactilVolante ~= 0 then
			volante = Conduccion.tactilVolante
		end
		if Conduccion.tactilAcelerador ~= 0 then
			acelerador = Conduccion.tactilAcelerador
		end
		volante = math.clamp(math.round(volante * 10) / 10, -1, 1)
		acelerador = math.clamp(math.round(acelerador * 10) / 10, -1, 1)
		local t = os.clock()
		if (volante ~= ultimoV or acelerador ~= ultimoA) and t - ultimoEnvio > 0.05 then
			ultimoV, ultimoA, ultimoEnvio = volante, acelerador, t
			evento:FireServer(volante, acelerador)
		end
	end)
end

return Conduccion
